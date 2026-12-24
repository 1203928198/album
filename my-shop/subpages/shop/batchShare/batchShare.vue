<template>
  <view class="container" :class="[{ 'is-batch-edit': true }]">
    <!-- 2026-10 新增：「筛选」入口放在「搜索框」和「搜索」按钮之间。
         外观与店铺页（subpages/user/user.vue）一致：上图标 + 下文字，已选条件时高亮；
         交互复用店铺页的全局筛选弹窗：点开 -> 选日期/来源/标签 -> 确定后回填 searchForm 并重拉列表。
         注意：u-search 自带的右侧「搜索」动作无法插入中间节点，这里关掉内置动作
         （show-action=false），用同尺寸的自定义「搜索」文字按钮接回原点击逻辑。 -->
    <view class="nav-bar">
      <view class="nav-bar-search">
        <u-search
          placeholder=" "
          v-model="searchText"
          :show-action="false"
          @custom="handleSearchBtnClick"
          @search="handleSearchBtnClick"
        ></u-search>
      </view>
      <view class="nav-bar-filter" :class="{ 'nav-bar-filter--active': hasActiveFilter }" @click="handleSearch">
        <image class="nav-bar-filter__icon" :src="filterIconSrc" mode="aspectFit"></image>
        <text class="nav-bar-filter__label">筛选</text>
      </view>
      <view class="nav-bar-action" @click="handleSearchBtnClick">搜索</view>
    </view>
    <view class="tab-bar-row">
      <view class="tab-bar">
        <text :class="{ active: tabIndex == 0 }" @click="handleTabChange(0)">综合</text>
        <text :class="{ active: tabIndex == 1 }" @click="handleTabChange(1)">上新</text>
        <text :class="{ active: tabIndex == 2 }" @click="handleTabChange(2)">价格</text>
      </view>
      <image
        style="width: 30rpx; height: 30rpx"
        src="https://qaw.wwyxc.xyz/api/files/images/public/filter.png"
        @click="handleSearch"
      ></image>
    </view>
    <view class="group-list" style="padding-top: 20rpx; padding-bottom: 20rpx">
      <z-paging
        ref="paging"
        v-model="productList"
        :defaultPageSize="20"
        @query="queryList"
        @listChange="handleListChange"
        :fixed="false"
        :auto="false"
      >
        <template v-if="productList.length">
          <view
            v-for="(group, groupIndex) in productList"
            :key="groupIndex"
            class="group"
          >
            <view class="product-row">
              <u-checkbox
                :value="group.isChecked"
                @change="handleCheckChange(group, $event)"
              ></u-checkbox>

              <!-- <view class="group-title">{{ group.name }}</view> -->
              <view class="product-item" @click="goToProductDetail(group)">
                <view class="product-header">
                  <view class="product-title product-title-main">
                    <template v-if="group.name">
                      {{ group.name }}
                    </template>
                    <template v-else-if="group.description">
                      {{ group.description }}
                    </template>
                  </view>
                  <view class="product-header-right">
                    <text class="product-time">{{
                      formatShareTime(group)
                    }}</text>
                  </view>
                </view>
                <!-- <view class="product-price-row" v-if="formatPrice(group.price)">
									<text class="product-price">￥{{ formatPrice(group.price) }}</text>
								</view> -->
                <ImageCardComponent
                  v-if="group.imageList"
                  :dataList="praseImageListToObjList(group.imageList)"
                ></ImageCardComponent>
              </view>
            </view>
          </view>
        </template>
        <template v-else-if="isLoading">
          <view class="loading-container">
            <u-loading size="40"></u-loading>
            <view class="loading-text">加载中...</view>
          </view>
        </template>
        <template v-else-if="isLoading == false">
          <view class="empty-container">
            <view class="empty-content">
              <view class="empty-icon"> </view>
              <view class="empty-text"> 暂无数据 </view>
            </view>
          </view>
        </template>
      </z-paging>
    </view>
    <view class="page-footer">
      <view class="footer-toolbar">
        <view class="footer-left">
          <view
            class="batch-circle-btn"
            :class="{ active: selectedCount == currentLimit }"
            @click="handleBatchToggle"
          >
            <view class="circle-inner">
              <!-- 							<u-icon name="checkbox-mark" color="#267aff" size="14"></u-icon> -->
            </view>
          </view>
          <view class="select-trigger" @click.stop="showDropdown = true">
            <text>{{ selectedCount }}/{{ currentLimit }}</text>
            <u-icon name="arrow-down"></u-icon>
          </view>
        </view>
        <view
          class="right"
          style="display: flex; align-items: center; gap: 20rpx"
        >
          <u-button
            style="flex: 1"
            type="primary"
            :disabled="!selectedCount"
            @click.stop="onShare"
            >批量分享</u-button
          >
        </view>
      </view>
    </view>
    <SearchProductDialog ref="searchProductDialog"></SearchProductDialog>
    <BatchSharePopup
      :show.sync="showSharePopup"
      :selectedCount="selectedCount"
      @share="handleBatchShare"
      @setting="handleShareSetting"
      @download="handleBatchDownload"
      @barcode="handlePrintBarcode"
      @optionChange="handleShareOptionChange"
    />
    <u-action-sheet
      :list="dropdownOptions"
      v-model="showDropdown"
      @click="handleDropdownChange"
      :cancel-btn="false"
    ></u-action-sheet>
    <!-- 海报画布 -->
    <PosterCanvas ref="posterCanvas" />
    <!-- 批量分享进度遮罩（2026-10-30 新增，需求「微信好友分享 / 拼图分享：增加界面加载提示」）。
         微信好友与朋友圈/拼图两条链路共用同一个遮罩，标题由 shareTask.title 决定。
         只在 App 端编译：这两条流程都依赖 uni.share，小程序/H5 进不来。
         用页面内遮罩而不是 uni.showLoading：分享时 App 会切到微信，
         系统 loading 看不见；这里的遮罩在用户返回 App 后仍能显示当前进度与「停止分享」入口。 -->
    <!-- #ifdef APP-PLUS -->
    <view v-if="shareTask.active" class="share-mask">
      <view class="share-panel">
        <view class="share-head">
          <text class="share-title">{{ shareTask.title || '批量分享' }}</text>
          <text class="share-count">{{ shareTask.shared }} / {{ shareTask.total }}</text>
        </view>
        <view class="share-bar">
          <view class="share-bar__inner" :style="{ width: sharePercent + '%' }"></view>
        </view>
        <text class="share-tip">{{ shareTip }}</text>
        <view class="share-stop" @click="stopShare">停止分享</view>
      </view>
    </view>
    <!-- #endif -->
  </view>
</template>

<script>
import { uploadUrl } from "@/utils/BaseUrl";
import { formatRelativeDayPrecise, formatRelativeTimePrecise } from "@/utils/validate.js";
import ImageCardComponent from "@/subpages/shop/batchShare/ImageCardComponent.vue";
import BatchSharePopup from "./BatchSharePopup.vue";
import {
  getUserInfo,
  loadUserInfo,
  getShopShareLink,
  getProductShareText,
  praseImageListToObjList as parseImageList,
} from "@/components/PosterCanvas/services";
import * as shareService from "./services/shareService.js";
import * as downloadService from "./services/downloadService.js";
// 【2026-10-31 新增｜需求「修复小程序商品链接跳转聚合页；完善分享好友、朋友圈、微信收藏、
// 复制链接能力」·批量分享路径】批量生成"逐商品"小程序短链。
// 为什么不复用 getShopShareLink：它返回的是店铺个性后缀（如 uv4f782y）或相对路由，
// 粘到微信里打不开任何页面；批量场景必须按商品生成短链，落点才是该商品详情页。
import { generateProductShortLinks } from "@/api/share.js";
import PosterCanvas from "@/components/PosterCanvas/PosterCanvas.vue";
import {
  consumeBatchShareSelection,
  getBatchShareSelectionLimit,
} from "@/utils/batchShareSelection.js";
export default {
  data() {
    return {
      isLoading: true, // 全局 loading
      uploadsrc: uploadUrl,
      tabIndex: 0,
      searchText: "",
      productIds: [],
      productList: [],
      userId: null,
      sortType: "comprehensive",
      priceAscending: false,
      keyword: "",
      searchForm: {
        startTime: "",
        endTime: "",
      },
      currentLimit: 20,
      selectedCount: 0,
      selectedProductIds: new Set(),
      allProductIds: [],
      isLoadingAllIds: false,
      isAtLimit: false,
      showSharePopup: false,
      showDropdown: false,
      // 批量分享的界面进度（2026-10-30 新增）。
      // 只是界面状态：真正的分享流程在 services/shareService.js（handleWechatFriendShare /
      // handleMomentsShare），通过 onProgress 回调把 phase/index/shared 回写到这里，
      // 模板据此渲染遮罩。channel 决定提示文案（wechat 好友 / moments 朋友圈）。
      shareTask: {
        active: false,
        channel: "",
        title: "",
        phase: "",
        index: 0,
        total: 0,
        shared: 0,
      },
      prefillProductIds: [],
      dropdownOptions: [
        { text: "10", value: 10 },
        { text: "20", value: 20 },
        { text: "30", value: 30 },
        { text: "60", value: 60 },
      ],
    };
  },

  watch: {
    userId(newVal, oldVal) {
      if (newVal !== oldVal) {
        this.allProductIds = [];
        this.clearSelection();
      }
    },
  },
  computed: {
    /**
     * 筛选入口是否处于“已选条件”状态。
     * searchForm 的日期/来源/标签任意一项有值就算命中，用于入口图标与文字高亮，
     * 与店铺页 user.vue 的 filter-icon--active 同义。
     */
    hasActiveFilter() {
      const form = this.searchForm || {};
      const hasList = (value) => Array.isArray(value) && value.length > 0;
      return !!(
        (form.startTime && String(form.startTime).trim()) ||
        (form.endTime && String(form.endTime).trim()) ||
        hasList(form.sourceList) ||
        hasList(form.categoryList)
      );
    },
    /** 筛选入口图标：未筛选用灰色图标，已筛选用高亮图标（与店铺页同一套静态图） */
    filterIconSrc() {
      return this.hasActiveFilter
        ? "/static/icons/filter-active.png"
        : "/static/icons/filter-gray.png";
    },
    /**
     * 批量分享：进度条百分比（按「已处理条数 / 总条数」算）。
     * 2026-10-30 新增。用 shared 而不是 index：index 在“正在处理第 N 条”时已经加 1，
     * 直接算会让进度条提前跳满，用户以为快结束了却还在等。
     */
    sharePercent() {
      const task = this.shareTask || {};
      const total = Number(task.total) || 0;
      if (!total) return 0;
      const shared = Math.min(Number(task.shared) || 0, total);
      return Math.max(0, Math.min(100, Math.round((shared / total) * 100)));
    },
    /**
     * 批量分享：当前阶段提示文案（对应 shareService 上报的 phase）。
     * 2026-10-30 新增，需求「增加界面加载提示」。
     * 【2026-10-31 扩展】新增两个渠道（favorite 微信收藏 / link 链接分享）的文案，
     * 因为不同渠道"用户要做什么"完全不同：好友是发会话、朋友圈是粘贴后发表、
     * 收藏是在微信收藏页确认、链接分享是选聊天窗口发送。
     */
    shareTip() {
      const task = this.shareTask || {};
      const total = Number(task.total) || 0;
      const shared = Number(task.shared) || 0;
      const channel = task.channel || "";
      const isMoments = channel === "moments";
      switch (task.phase) {
        case "poster":
          return `正在生成第 ${task.index || 1} 张海报…`;
        case "sharing":
          if (channel === "favorite") {
            return `正在调起微信收藏（第 ${task.index || 1} 条）…`;
          }
          if (channel === "link") {
            return `正在调起微信发送链接（第 ${task.index || 1} 条）…`;
          }
          return isMoments
            ? `正在调起微信朋友圈（第 ${task.index || 1} 条）…`
            : `正在调起微信（第 ${task.index || 1} 条）…`;
        case "waiting":
          if (channel === "favorite") {
            return "请在微信「添加到收藏」页面确认，完成后返回 App 继续下一条";
          }
          if (channel === "link") {
            return "请选择聊天并发送链接，发送后返回 App 继续下一条";
          }
          return isMoments
            ? "请在微信朋友圈粘贴文案并发表，完成后返回 App 继续下一条"
            : "请把海报发送给好友，发送后返回 App 继续下一条";
        case "shared":
          return shared >= total && total > 0
            ? "全部完成"
            : `已完成 ${shared} 条，准备下一条…`;
        default:
          return "准备中…";
      }
    },
  },
  components: {
    ImageCardComponent,
    BatchSharePopup,
    PosterCanvas,
  },
  created() {
    // 自动勾选流程标记（非响应式，仅逻辑开关）
    this._autoFillPending = false;
    this._autoFillRequesting = false;
    this._autoFillLastLen = -1;
    // 批量分享的「停止」标记（非响应式，仅逻辑开关）。
    // 由 stopShare() 置 true，shareService 在每条开始前 / 当前条结束后读取。
    // 微信好友、微信收藏、朋友圈、链接分享四条渠道共用同一个标记。
    this._shareCancelled = false;
    // 【2026-10-31 新增】逐商品短链缓存：商品ID(字符串) → 短链。
    // 非响应式，只用于避免同一次停留期间反复请求 /shop/generate-short-links
    //（例如先分享"文案带链接"的微信好友、再点"链接分享"，不应该重复生成同一批短链）。
    // 不放 data：缓存变化不需要触发渲染，放 data 会让 Vue 深度遍历这张表。
    this._shortLinkCache = new Map();
  },
  methods: {
    async loadPrefillProducts() {
      if (!this.prefillProductIds.length) return [];
      // 后端 /product/batchGetByIds 单次最多 20 个 id，超了整个请求会 400, 定位弹窗预勾选最多 60 个。
      // 否则预选商品加载不到 → 列表不回显勾选（预勾选形同失效）。
      const PREFILL_CHUNK_SIZE = 20;
      const chunks = [];
      for (let i = 0; i < this.prefillProductIds.length; i += PREFILL_CHUNK_SIZE) {
        chunks.push(this.prefillProductIds.slice(i, i + PREFILL_CHUNK_SIZE));
      }
      const results = await Promise.all(
        chunks.map((ids) =>
          this.$post("/product/batchGetByIds", ids, { showLoading: false }).catch((error) => {
            console.error("[batchShare] 加载预选商品失败:", error);
            return null;
          }),
        ),
      );
      const products = [];
      results.forEach((res) => {
        if (res && res.code === 200 && Array.isArray(res.data)) products.push(...res.data);
      });
      return products;
    },
    applyPrefillSelection(products) {
      if (!this.prefillProductIds.length) return;
      const availableIds = new Set(
        (products || [])
          .map((item) => item && item.id)
          .filter((id) => id !== null && id !== undefined)
          .map((id) => String(id)),
      );
      const selectedIds = this.prefillProductIds.filter((id) => availableIds.has(String(id)));
      this.selectedProductIds = new Set(selectedIds);
      this.selectedCount = this.selectedProductIds.size;
      this.currentLimit = getBatchShareSelectionLimit(this.selectedCount);
      this.prefillProductIds = [];
    },
    formatTime(updateTime) {
      return formatRelativeDayPrecise(updateTime);
    },
    formatShareTime(group) {
      const shareTime = group && (group.shareTime || group.share_time);
      if (shareTime) {
        const relativeTime = formatRelativeTimePrecise(shareTime);
        const shareTimeText = relativeTime.replace(/发布$/, '');
        return `${shareTimeText}分享`;
      }
      return "";
    },
    /**
     * 跳转到商品详情页
     * @param { group } - 商品分组对象
     */
    goToProductDetail(group) {
      const productId = group && (group.id || group.productId);
      if (!productId) return;
      uni.navigateTo({
        url: `/subpages/shop/productDetail/productDetail?id=${productId}`,
      });
    },
    formatPrice(price) {
      if (price === null || price === undefined || price === "") return null;
      const num = typeof price === "number" ? price : parseFloat(price);
      if (isNaN(num)) return null;
      if (num === 0) return null;
      return num.toFixed(2);
    },
    /**
     * 解析商品图片/视频列表（模板入口）
     */
    praseImageListToObjList(listStr, useThumb = true) {
      return parseImageList(listStr, useThumb);
    },
    handleTabChange(index) {
      this.tabIndex = index;

      // 设置排序类型
      switch (index) {
        case 0:
          this.sortType = "comprehensive";
          break;
        case 1:
          this.sortType = "new";
          break;
        case 2:
          this.sortType = "price";
          break;
      }

      // 切换排序后按新查询重新自动勾选（默认勾选数量 currentLimit）；
      // 若存在待应用的预选（batchTransfer 分享选中跳转而来），则保留预选逻辑不清空
      if (this.prefillProductIds && this.prefillProductIds.length) {
        this.clearSelection();
      } else {
        this.beginAutoFillSelection();
      }

      // 重新加载数据
      this.$refs.paging.reload();
    },
    handleSearchBtnClick() {
      // 搜索条件变化：勾选集合必须与新的列表范围一致，重置后按默认数量重新勾选
      this.beginAutoFillSelection();
      // 重新加载数据
      this.$refs.paging.reload();
    },
    getCategoryFilterValue() {
      const list =
        this.searchForm && Array.isArray(this.searchForm.categoryList)
          ? this.searchForm.categoryList
          : [];
      if (list.length > 0 && list[0] && list[0].id != null)
        return list.map(item => item.id).filter(id => !!id).sort().join(',');
      return "";
    },
    getSourceFilterValue() {
      const list =
        this.searchForm && Array.isArray(this.searchForm.sourceList)
          ? this.searchForm.sourceList
          : [];
      if (list.length > 0 && list[0] && list[0].id != null)
        return list.map(item => item.id).filter(id => !!id).sort().join(',');
      return "";
    },
    createQueryParam() {
      const params = {
        sortType: this.sortType,
        status: "published",
        keyword: this.searchText,
      };

      const categoryList = this.getCategoryFilterValue();
      const sourceList = this.getSourceFilterValue();
      if (categoryList) params.categoryList = categoryList;
      if (sourceList) params.sourceList = sourceList;
      const sourceUserId = this.searchForm && Array.isArray(this.searchForm.sourceUserId) && this.searchForm.sourceUserId.length > 0 ? this.searchForm.sourceUserId : '';
      if (sourceUserId) params.sourceUserId = sourceUserId;
      if (this.searchForm && this.searchForm.startTime)
        params.startTime = this.searchForm.startTime;
      if (this.searchForm && this.searchForm.endTime)
        params.endTime = this.searchForm.endTime;

      if (this.tabIndex === 1) {
        params.sortBy = "createTime";
        params.sortOrder = "desc";
      } else if (this.tabIndex === 2) {
        params.sortBy = "price";
        params.sortOrder = "asc";
      }
      return params;
    },
    async queryList(pageNo, pageSize) {
      try {
        const params = this.createQueryParam();

        // 第一页请求时显示加载状态
        if (pageNo === 1) {
          this.isLoading = true;
        }

        const resultList = [];

        // 循环请求 每次最多 500 条
        if (pageSize > 500) {
          params.size = 500;
        } else {
          params.size = pageSize;
        }

        let currentPageNo = pageNo;
        while ((currentPageNo - pageNo) * 500 < pageSize) {
          params.page = currentPageNo++;

          if (pageSize > 100) {
            uni.showLoading({
              title: `加载中... ${Math.trunc(
                (100 * params.size * (currentPageNo - 1 - pageNo)) / pageSize,
              )}% `,
              mask: false,
            });
          }
          const res = await this.$get(
            `/product/userLite/${this.userId}`,
            params,
            { showLoading: false },
          );
          if (res && res.data.products) {
            res.data.products.forEach((item) => {
              if (this.selectedProductIds.has(item.id)) {
                item.isChecked = true;
              }
              resultList.push(item);
            });
          } else {
            break;
          }
        }
        if (pageNo === 1 && this.prefillProductIds.length) {
          const prefillProducts = await this.loadPrefillProducts();
          this.applyPrefillSelection(prefillProducts);
          const prefillIds = new Set(prefillProducts.map((item) => String(item.id)));
          const regularProducts = resultList.filter((item) => !prefillIds.has(String(item.id)));
          resultList.splice(0, resultList.length, ...prefillProducts, ...regularProducts);
        }
        resultList.forEach((item) => {
          item.isChecked = this.selectedProductIds.has(String(item.id));
        });
        await this.$refs.paging.complete(resultList);
      } catch (error) {
        console.error("[batchProduct][queryList] 查询失败:", error);
        this.$refs.paging.complete(false);
        uni.showToast({
          title: error.message || "加载失败",
          icon: "none",
        });
      } finally {
        uni.hideLoading();
        this.isLoading = false;
      }
    },
    handleListChange(list) {
      // 超过已记录 id 列表时 同步 已记录id 列表
      if (list.length > this.productIds.length) {
        this.productIds = list.map(({ id }) => id);
      }
      // 自动勾选流程中：列表数据每变化一次就按“当前可见行前 currentLimit 项”重新勾选，
      // 保证勾选计数与勾选格子一致；行数不足时自动翻页补足
      this.$nextTick(() => {
        if (this._autoFillPending) {
          this.applyAutoFillSelection();
        }
      });
    },

    handleCheckChange(group, e) {
      // 用户手动勾选：结束自动勾选流程，避免自动翻页勾选覆盖用户意图
      this.cancelAutoFillSelection();
      this.productList.some((item) => {
        if (item.id === group.id) {
          // 选中
          if (e.value) {
            if (this.selectedProductIds.size >= this.currentLimit) {
              uni.showToast({
                title: `最多选择 ${this.currentLimit} 项`,
                icon: "none",
              });
              item.isChecked = false;
              return true;
            }
            this.selectedProductIds.add(group.id);
            this.selectedCount = this.selectedProductIds.size;
            item.isChecked = true;
            // 反选
          } else {
            this.selectedProductIds.delete(group.id);
            this.selectedCount = this.selectedProductIds.size;
            item.isChecked = false;
          }
          return true;
        }
      });
    },

    handleBatchToggle() {
      // 没选满当前上限时点击：选满；已选满时点击：清空
      if (this.selectedCount >= this.currentLimit) {
        this.cancelAutoFillSelection();
        this.clearSelection();
      } else {
        this.beginAutoFillSelection();
      }
    },
    /**
     * 结束“自动勾选至 currentLimit”的流程（用户手动勾选/分享完成后调用）
     */
    cancelAutoFillSelection() {
      this._autoFillPending = false;
      this._autoFillRequesting = false;
    },
    /**
     * 开启“按当前列表自动勾选至 currentLimit”的流程：
     * 清空旧勾选 -> 立即按可见行勾选 -> 行数不足时自动翻页补足
     */
    beginAutoFillSelection() {
      this._autoFillPending = true;
      this._autoFillRequesting = false;
      this._autoFillLastLen = -1;
      this.clearSelection();
      this.$nextTick(() => this.applyAutoFillSelection());
    },
    /**
     * 执行自动勾选：取当前已加载列表的前 currentLimit 项为勾选集合，
     * 保证「勾选计数 == 可见勾选格子数」一致。
     * 若已加载行数不足且服务端还有数据，自动继续翻页补齐后再勾选。
     */
    applyAutoFillSelection() {
      if (!this._autoFillPending) return;
      const list = this.productList || [];
      // 列表尚未加载完成：等待后续 listChange 再处理
      if (!list.length) return;

      const limit = this.currentLimit;
      const target = Math.min(limit, list.length);
      const ids = list
        .slice(0, target)
        .map((item) => item && item.id)
        .filter((id) => id !== null && id !== undefined);
      this.selectedProductIds = new Set(ids.map((id) => String(id)));
      this.selectedCount = this.selectedProductIds.size;
      list.forEach((item) => {
        item.isChecked = this.selectedProductIds.has(String(item.id));
      });

      // 已凑满或数据已加载完毕，结束自动勾选
      if (list.length >= limit) {
        this._autoFillPending = false;
        return;
      }
      // 数据不足 limit 且无法继续增长（已到最后一页），结束
      if (list.length <= this._autoFillLastLen) {
        this._autoFillPending = false;
        return;
      }
      this._autoFillLastLen = list.length;
      if (!this._autoFillRequesting) {
        this._requestMorePagesForAutoFill(limit);
      }
    },
    /**
     * 自动翻页补足数据（z-paging.refreshToPage 会按 1..N 页累计加载）
     */
    _requestMorePagesForAutoFill(limit) {
      const paging = this.$refs && this.$refs.paging;
      if (!paging || typeof paging.refreshToPage !== "function") {
        this._autoFillPending = false;
        return;
      }
      const pageSize =
        Number((paging.pageSize != null && paging.pageSize) || (paging.defaultPageSize != null && paging.defaultPageSize)) ||
        20;
      const needPages = Math.max(1, Math.ceil(limit / pageSize));
      this._autoFillRequesting = true;
      let promise = null;
      try {
        promise = paging.refreshToPage(needPages);
      } catch (e) {
        promise = null;
      }
      const done = () => {
        this._autoFillRequesting = false;
        this.$nextTick(() => this.applyAutoFillSelection());
      };
      if (promise && typeof promise.then === "function") {
        promise.then(done, done);
      } else {
        setTimeout(done, 0);
      }
    },
    clearSelection() {
      this.selectedProductIds = new Set();
      this.selectedCount = 0;
      this.isAtLimit = false;
      this.productList.forEach((item) => {
        item.isChecked = false;
      });
    },

    async reloadProductIds(limit) {
      // 拉取id列表（携带与列表一致的 关键词/日期/分类/来源 筛选，保证“勾选范围==当前筛选范围”）
      const filterParams = this.createQueryParam();
      const params = {
        limitNum: limit,
      };
      ["keyword", "startTime", "endTime", "categoryList", "sourceList"].forEach((key) => {
        if (filterParams[key]) params[key] = filterParams[key];
      });
      const res = await this.$get(
        `/product/batch/productId/${this.userId}`,
        params,
        { showLoading: false },
      );
      if (res && res.data) {
        this.productIds = res.data;
      } else {
        throw Error("拉取商品id列表");
      }
    },

    updateGroupedProductsChecked() {
      this.productList.forEach((item) => {
        item.isChecked = this.selectedProductIds.has(String(item.id));
      });
    },
    /**
     * 切换选择数量限制（10/20/30/60）
     */
    async handleDropdownChange(index) {
      if (index === null || index === undefined) return;
      const option = this.dropdownOptions[index];

      if (option == null || option.value == null) {
        return;
      }

      this.currentLimit = option.value;

      // 拉取对应数量的商品 ID（用于列表有效性校验），并清空旧勾选按新上限自动勾选
      try {
        await this.reloadProductIds(this.currentLimit);
      } catch (e) {
        console.error("[batchShare] 拉取商品id列表失败:", e);
      }
      this.beginAutoFillSelection();
    },
    /**
     * 打开批量分享弹窗
     */
    onShare() {
      if (!this.selectedCount) return;
      if (this.selectedCount > this.currentLimit) {
        uni.showToast({
          title: `最多分享 ${this.currentLimit} 项`,
          icon: "none",
        });
        return;
      }
      this.showSharePopup = true;
    },
    /**
     * 获取已选中商品的图片链接列表
     */
    getSelectedImageUrls() {
      const urls = [];
      this.productList.forEach((item) => {
        const isSelected =
          this.selectedProductIds.has(item.id) ||
          this.selectedProductIds.has(String(item.id));
        if (isSelected && item.imageList) {
          const images = parseImageList(item.imageList);
          if (images && images.length > 0) {
            const firstImg = images[0];
            const url =
              firstImg.fileType === "video"
                ? firstImg.coverUrl || firstImg.fileUrl
                : firstImg.fileUrl;
            if (url) urls.push(url);
          }
        }
      });
      return urls;
    },
    /**
     * 获取已选中商品的所有图片/视频媒体列表
     * @returns {Array<{url: string, type: 'image' | 'video'}>}
     */
    getSelectedMediaUrls() {
      const mediaList = [];
      this.productList.forEach((item) => {
        const isSelected =
          this.selectedProductIds.has(item.id) ||
          this.selectedProductIds.has(String(item.id));
        if (isSelected && item.imageList) {
          const images = parseImageList(item.imageList);
          if (images && images.length > 0) {
            images.forEach((img) => {
              if (!img || !img.fileUrl) return;
              const isVideo = img.fileType === "video";
              mediaList.push({
                url: img.fileUrl,
                type: isVideo ? "video" : "image",
              });
            });
          }
        }
      });
      return mediaList;
    },
    /**
     * 生成单个商品海报（使用 PosterCanvas 组件）
     */
    async createProductPoster(product, options = {}) {
      return this.$refs.posterCanvas.generate(product, options);
    },
    /**
     * 批量生成"逐商品"小程序短链。
     *
     * <p>【2026-10-31 新增｜需求「修复小程序商品链接跳转聚合页；完善分享好友、朋友圈、微信收藏、
     * 复制链接能力」·批量分享路径】</p>
     *
     * <p>为什么在分享<b>开始前</b>一次性批量取，而不是在逐条分享时按条请求：</p>
     * <ol>
     *   <li>逐条分享的节奏是"调起微信 → 等用户返回 → 下一条"，若每条之间还夹一次短链请求，
     *       用户会明显感到卡顿；</li>
     *   <li>微信短链接口有频率限制，分批集中调用（后端并发 + Redis 缓存）比逐条更容易成功。</li>
     * </ol>
     *
     * <p>缓存口径：同一次页面停留期间按商品 ID 缓存成功的短链；未拿到的下次会重试。
     * <b>失败不阻断分享</b>：拿不到短链的商品只是"文案里没有链接"，仍照常发海报/文案。</p>
     *
     * 副作用与边界：本方法会短暂显示系统 loading（"生成商品链接中..."），
     * 只在用户确实需要链接（勾选了"文案带链接"或点了"链接分享"）时才调用。
     *
     * @param {Array} selectedProducts 本次要分享的商品列表
     * @returns {Promise<Map<string, string>>} 商品ID(字符串) → 短链；失败的商品不在 Map 里
     */
    async resolveProductShortLinks(selectedProducts) {
      const products = Array.isArray(selectedProducts) ? selectedProducts : [];
      // 只取有 id 的商品：批量分享的列表项一定带 id，这里只是防御脏数据
      const ids = products
        .map((product) => (product && product.id != null ? String(product.id) : ""))
        .filter((id) => !!id);
      if (!ids.length) return new Map();
      if (!this._shortLinkCache) this._shortLinkCache = new Map();

      const missing = Array.from(new Set(ids)).filter(
        (id) => !this._shortLinkCache.has(id),
      );
      if (missing.length) {
        uni.showLoading({ title: "生成商品链接中...", mask: true });
        try {
          // api/share.js 内部已按 20 条一批拆分请求，单批失败只影响该批（缺失的按"无链接"降级）
          const fetched = await generateProductShortLinks(missing);
          fetched.forEach((link, id) => {
            this._shortLinkCache.set(id, link);
          });
        } catch (e) {
          console.error("[batchShare] 生成商品短链失败:", e);
        } finally {
          uni.hideLoading();
        }
      }

      const result = new Map();
      ids.forEach((id) => {
        const link = this._shortLinkCache.get(id);
        if (link) result.set(id, link);
      });
      return result;
    },
    /**
     * 选择分享方式
     */
    async handleBatchShare({ type, label, options }) {
      // 用户触发了分享动作：固定按当前勾选集合执行，停止自动补选翻页
      this.cancelAutoFillSelection();
      const imageUrls = this.getSelectedImageUrls();
      console.log(
        "[batchShare] 分享方式:",
        type,
        label,
        options,
        "选中图片:",
        imageUrls,
      );

      // 【2026-10-31 改动｜需求「修复网址链接分享逻辑，对标参考APP」】
      // 改动前：这里对**所有**分享方式统一校验"必须选中了图片"，没有图就弹
      // 「没有可分享的图片」直接 return。但「链接分享」分享的是短链文本，跟商品图片毫无关系
      // （无图商品、或图片解析失败的商品同样有链接、同样应该能分享），于是无图商品点链接分享
      // 会被这句校验误拦，用户完全不知道为什么。
      // 改动后：把校验下沉到真正依赖素材的渠道（朋友圈各模式 / 微信好友 / 微信收藏）内部，
      // 走到各自分支开头时才拦；「链接分享」不做任何图片校验，直接可用。
      // 副作用：其它渠道的提示文案与时序不变（仍是「没有可分享的图片」），只是校验位置从方法入口
      // 挪到了分支入口；链接分享在"无图 + 有商品"的情况下从"被拦"变为"正常分享"。
      const hasShareableImage = !!(imageUrls && imageUrls.length);
      const ensureShareableImage = () => {
        if (hasShareableImage) return true;
        uni.showToast({ title: "没有可分享的图片", icon: "none" });
        return false;
      };

      const userInfo = getUserInfo(this.$store, {
        uploadUrl: this.uploadsrc,
      });
      const shopLink = getShopShareLink(userInfo, this.userId);

      // 朋友圈分享：single-moments / puzzle / puzzle-auto / auto-moments
      // 打开微信发布页后自动粘贴文案；puzzle-auto 与 auto-moments 额外自动点击「发表」（全自动模式）。
      //
      // 【2026-10-31 变更｜需求「…完善分享好友、朋友圈、微信收藏、复制链接能力」】
      // 「朋友圈·全自动分享」(auto-moments) 原本是占位——点了一律提示「全自动分享功能待开发」，
      // 入口在、功能没有，验收时必然被当成 bug。现在接入真实流程：
      // 海报与文案口径和「朋友圈·单图」完全一致（不走九宫格拼图），只把 mode 设为 'full'：
      //  · Android：原生无障碍插件自动粘贴文案并自动点「发表」（shareService.pasteShareTextToMoments）；
      //  · iOS：微信未开放自动发表能力，降级为"文案进剪贴板 + 用户手动粘贴发表"（与单图分享一致）。
      // 门槛：Android 需要无障碍 + 悬浮球权限，未授权时 handleMomentsShare 会停在授权前并保留勾选，
      //       用户授权后可原样重试，不会出现"假成功"。
      if (
        type === "single-moments" ||
        type === "puzzle" ||
        type === "puzzle-auto" ||
        type === "auto-moments"
      ) {
        // 朋友圈各模式都要出海报（本质是图片），因此仍然要求有图；无图时给同一句提示后返回
        if (!ensureShareableImage()) return;
        const selectedProducts = this.productList.filter((item) => {
          return (
            this.selectedProductIds.has(item.id) ||
            this.selectedProductIds.has(String(item.id))
          );
        });
        const posterOptions =
          type === "puzzle" || type === "puzzle-auto" ? { ...options, puzzle: true } : options;
        // 全自动发表只对 puzzle-auto（拼图）与 auto-moments（单图）开启，其余走半自动（仅粘贴文案）
        const mode = type === "puzzle-auto" || type === "auto-moments" ? "full" : "semi";
        // 【2026-10-31 新增】勾选了「文案带链接」时，先按商品批量取短链，逐条文案拼该商品的短链
        //（落点是商品详情页，不再是以前那条写死的聚合链接）。没勾选就完全不请求接口。
        // 失败不阻断：拿不到短链的商品只是文案里没有链接，海报照常发。
        const linkMap =
          options && options.withLink
            ? await this.resolveProductShortLinks(selectedProducts)
            : null;
        // 2026-10-30（需求「拼图分享支持单图、多拼图…」反馈的与微信好友相同的问题）：
        // 与微信好友一致——先关分享弹窗（否则 u-popup 盖住进度遮罩）、复位停止标记、
        // 通过 onProgress/shouldCancel 把进度与「停止」接到界面遮罩上。
        this.showSharePopup = false;
        this._shareCancelled = false;
        this.shareTask = {
          active: true,
          channel: "moments",
          title:
            type === "single-moments"
              ? "朋友圈单图批量分享"
              : type === "auto-moments"
                ? "朋友圈全自动批量分享"
                : "朋友圈拼图批量分享",
          phase: "poster",
          index: 0,
          total: selectedProducts.length,
          shared: 0,
        };
        let result = null;
        try {
          result = await shareService.handleMomentsShare({
            type,
            options: posterOptions,
            selectedProducts,
            mode,
            posterCreator: (product, opts) =>
              this.createProductPoster(product, opts),
            shareTextGetter: (product, opts) =>
              getProductShareText(product, {
                ...opts,
                shopLink,
                // 该商品的短链；为空（未勾选带链接 / 该条生成失败）时文案只保留商品名与价格
                link: linkMap
                  ? linkMap.get(String(product && product.id)) || ""
                  : "",
              }),
            onProgress: (payload) => this.handleShareProgress(payload),
            shouldCancel: () => this._shareCancelled,
          });
        } finally {
          // 无论完成、中止还是抛异常（含未授权无障碍权限）都要收起遮罩
          this.shareTask = { ...this.shareTask, active: false };
        }
        const sharedCount = Number((result && result.sharedCount) || 0);
        const total = Number((result && result.total) || selectedProducts.length);
        if (result && result.completed) {
          this.cancelAutoFillSelection();
          this.clearSelection();
          uni.showToast({
            title: `已分享 ${sharedCount}/${total} 条`,
            icon: "none",
          });
        } else if (result && result.stopped) {
          // 用户点了「停止分享」或权限被拒：保留勾选，方便处理后继续
          uni.showToast({
            title: `已停止，本次已分享 ${sharedCount}/${total} 条`,
            icon: "none",
          });
        }
        return;
      }

      // 微信好友：批量分享图片到微信好友
      if (type === "wechat-friend") {
        // 微信好友发的是海报（图片），无图时给同一句提示后返回
        if (!ensureShareableImage()) return;
        const selectedProducts = this.productList.filter((item) => {
          return (
            this.selectedProductIds.has(item.id) ||
            this.selectedProductIds.has(String(item.id))
          );
        });
        // 2026-10-30（需求「微信好友分享：修复分享失败、响应慢问题，增加界面加载提示」）：
        // ① 进度遮罩由本页承载，先关掉分享弹窗，否则 u-popup 会盖在遮罩上方，用户看不到进度；
        // ② 复位「停止」标记，并初始化进度状态（总数先按当前勾选条数给出，避免首帧显示 0/0）。
        this.showSharePopup = false;
        this._shareCancelled = false;
        // 【2026-10-31 新增】与朋友圈分支同一口径：勾选「文案带链接」时先批量取逐商品短链。
        // 微信好友是"把海报发到会话 + 手动粘贴文案"，文案里带链接才是甲方要的效果。
        const linkMap =
          options && options.withLink
            ? await this.resolveProductShortLinks(selectedProducts)
            : null;
        this.shareTask = {
          active: true,
          channel: "wechat",
          title: "微信好友批量分享",
          phase: "poster",
          index: 0,
          total: selectedProducts.length,
          shared: 0,
        };
        let result = null;
        try {
          result = await shareService.handleWechatFriendShare({
            selectedProducts,
            options,
            posterCreator: (product, opts) =>
              this.createProductPoster(product, opts),
            shareTextGetter: (product, opts) =>
              getProductShareText(product, {
                ...opts,
                shopLink,
                // 该商品的短链；为空（未勾选带链接 / 该条生成失败）时文案只保留商品名与价格
                link: linkMap
                  ? linkMap.get(String(product && product.id)) || ""
                  : "",
              }),
            // 进度与「停止」都以回调形式传进去：service 不直接碰界面状态，便于其它页面复用
            onProgress: (payload) => this.handleShareProgress(payload),
            shouldCancel: () => this._shareCancelled,
          });
        } finally {
          // 无论完成、中止还是抛异常都要收起遮罩，不能把界面锁死
          this.shareTask = { ...this.shareTask, active: false };
        }
        const sharedCount = Number((result && result.sharedCount) || 0);
        const total = Number((result && result.total) || selectedProducts.length);
        if (result && result.completed) {
          this.cancelAutoFillSelection();
          this.clearSelection();
          uni.showToast({
            title: `已分享 ${sharedCount}/${total} 条`,
            icon: "none",
          });
        } else if (result && result.stopped) {
          // 用户点了「停止分享」：保留勾选，方便继续挑剩下的再分享
          uni.showToast({
            title: `已停止，本次已分享 ${sharedCount}/${total} 条`,
            icon: "none",
          });
        }
        return;
      }

      // 微信收藏：批量把海报逐条调起微信"添加到收藏"
      // 【2026-10-31 新增｜需求「…完善分享好友、朋友圈、微信收藏、复制链接能力」】
      // 流程与「微信好友」同构（海报 → 调起微信 → 等用户返回 → 下一条），差异有三处：
      // ① scene 由服务层切成 WXSceneFavorite；② 不写剪贴板（收藏的是图片，没有粘贴文案这一步）；
      // ③ 小程序/H5 端由服务层统一提示「批量收藏请在 App 端操作」（遵循"仅 App 可批量分享"的既定口径）。
      if (type === "wechat-favorite") {
        // 微信收藏收藏的是海报（图片），无图时给同一句提示后返回
        if (!ensureShareableImage()) return;
        const selectedProducts = this.productList.filter((item) => {
          return (
            this.selectedProductIds.has(item.id) ||
            this.selectedProductIds.has(String(item.id))
          );
        });
        this.showSharePopup = false;
        this._shareCancelled = false;
        this.shareTask = {
          active: true,
          channel: "favorite",
          title: "微信收藏批量分享",
          phase: "poster",
          index: 0,
          total: selectedProducts.length,
          shared: 0,
        };
        let result = null;
        try {
          result = await shareService.handleWechatFavoriteShare({
            selectedProducts,
            options,
            posterCreator: (product, opts) =>
              this.createProductPoster(product, opts),
            // 收藏不需要文案（服务层不会复制到剪贴板），但保留 getter 以便后续改文案口径
            shareTextGetter: (product, opts) =>
              getProductShareText(product, { ...opts, shopLink }),
            onProgress: (payload) => this.handleShareProgress(payload),
            shouldCancel: () => this._shareCancelled,
          });
        } finally {
          this.shareTask = { ...this.shareTask, active: false };
        }
        const sharedCount = Number((result && result.sharedCount) || 0);
        const total = Number((result && result.total) || selectedProducts.length);
        if (result && result.completed) {
          this.cancelAutoFillSelection();
          this.clearSelection();
          uni.showToast({
            title: `已收藏 ${sharedCount}/${total} 条`,
            icon: "none",
          });
        } else if (result && result.stopped) {
          // 用户点了「停止分享」或非 App 端被拦截：保留勾选，方便继续
          uni.showToast({
            title: `已停止，本次已收藏 ${sharedCount}/${total} 条`,
            icon: "none",
          });
        }
        return;
      }

      // 链接分享：逐商品短链（2026-10-31 重写）
      // 【需求「修复小程序商品链接跳转聚合页；完善…复制链接能力」】
      // 改动前：只把 getShopShareLink() 的返回值（店铺个性后缀 / 相对路由）发出去或复制，
      // 接收方打不开任何页面。改动后：先按商品批量取短链（落点=该商品详情页），再：
      //  · App 端逐条调起微信发送文本（进度遮罩 + 可停止，与其它批量渠道同节奏）；
      //  · 小程序/H5 端合并成多行文本一次性复制（"复制链接"能力的落点）。
      // 【2026-10-31 补充】本渠道**不校验图片**：分享的是短链文本，商品有没有图都能分享
      //（无图商品、图片解析失败的商品同样需要能发链接）；图片校验已下沉到其它依赖素材的渠道。
      if (type === "link") {
        const selectedProducts = this.productList.filter((item) => {
          return (
            this.selectedProductIds.has(item.id) ||
            this.selectedProductIds.has(String(item.id))
          );
        });
        const linkMap = await this.resolveProductShortLinks(selectedProducts);
        this.showSharePopup = false;
        this._shareCancelled = false;
        this.shareTask = {
          active: true,
          channel: "link",
          title: "批量分享商品链接",
          phase: "sharing",
          index: 0,
          total: selectedProducts.length,
          shared: 0,
        };
        let result = null;
        try {
          result = await shareService.handleProductLinkShare({
            selectedProducts,
            linkMap,
            // 文案 = 商品名 + 价格 + 该商品短链；短链在 service 内部按商品取，为空则只有前两项
            textGetter: (product, { link }) =>
              getProductShareText(product, { link }),
            onProgress: (payload) => this.handleShareProgress(payload),
            shouldCancel: () => this._shareCancelled,
          });
        } finally {
          this.shareTask = { ...this.shareTask, active: false };
        }
        const sharedCount = Number((result && result.sharedCount) || 0);
        const total = Number((result && result.total) || selectedProducts.length);
        // 小程序 / H5 端"复制链接"的提示由 service 内部弹出（「已复制 N 条商品链接」），
        // 这里只清理勾选，避免重复提示。
        // #ifdef APP-PLUS
        if (result && result.completed) {
          this.cancelAutoFillSelection();
          this.clearSelection();
          uni.showToast({
            title: `已发送 ${sharedCount}/${total} 条链接`,
            icon: "none",
          });
        } else if (result && result.stopped) {
          uni.showToast({
            title: `已停止，本次已发送 ${sharedCount}/${total} 条`,
            icon: "none",
          });
        }
        // #endif
        // #ifndef APP-PLUS
        if (result && result.completed) {
          this.cancelAutoFillSelection();
          this.clearSelection();
        }
        // #endif
        return;
      }
    },
    /**
     * 批量分享：进度回调（2026-10-30 新增，需求「增加界面加载提示」）。
     *
     * 由 shareService#handleWechatFriendShare / #handleWechatFavoriteShare / #handleMomentsShare /
     * #handleProductLinkShare 在每条开始 / 结束时调用，
     * 把阶段写进 shareTask，模板据此渲染遮罩里的进度条与提示文案。
     *
     * @param {{phase: string, index: number, total: number, shared: number}} payload
     *        phase：poster 生成海报 / sharing 调起微信 / waiting 等待返回 / shared 本条结束
     */
    handleShareProgress(payload) {
      if (!payload) return;
      const prev = this.shareTask || {};
      this.shareTask = {
        ...prev,
        active: true,
        phase: payload.phase || "",
        index: Number(payload.index) || 0,
        total: Number(payload.total) || Number(prev.total) || 0,
        shared: Number(payload.shared) || 0,
      };
    },
    /**
     * 「停止分享」按钮（2026-10-30 新增）。
     *
     * 只置标记，不强行打断正在进行的微信分享：打断会让用户停在微信里不知所措。
     * shareService 会在「下一条开始前」和「当前条结束后」读取该标记，读到就中止剩余条目。
     * 微信好友与朋友圈两个渠道共用这个标记。
     */
    stopShare() {
      this._shareCancelled = true;
      uni.showToast({ title: "将在当前这条结束后停止", icon: "none" });
    },
    /**
     * 分享完成后刷新商品列表（重新拉取 ID 列表并重新加载当前页）
     */
    async refreshProductList() {
      try {
        if (this.productIds.length > 0) {
          await this.reloadProductIds(this.productIds.length);
        }
        if (this.$refs.paging) {
          await this.$refs.paging.reload();
        }
      } catch (e) {
        console.error("[batchShare] 刷新商品列表失败:", e);
      }
    },
    /**
     * 分享设置
     */
    handleShareSetting() {
      uni.showToast({ title: "分享设置", icon: "none" });
    },
    /**
     * 批量下载
     */
    async handleBatchDownload({ options }) {
      console.log("[batchShare] 批量下载", options);
      const mediaList = this.getSelectedMediaUrls();

      if (!mediaList || mediaList.length === 0) {
        uni.showToast({ title: "没有可下载的图片或视频", icon: "none" });
        return;
      }

      // H5 端无法直接保存到相册：改为逐个文件触发浏览器下载（图片 + 视频），
      // 失败的项由 handleH5Download 内部统一回退（打开首个失败文件 + 复制链接）。
      // 这里必须 await，否则后续逻辑会在下载还没结束时继续执行（弹窗已关、提示已出）。
      // #ifdef H5
      await downloadService.handleH5Download(mediaList);
      // #endif
      // #ifndef H5
      await downloadService.handleBatchDownloadToAlbum(mediaList);
      // #endif
    },
    /**
     * 打商品条码
     */
    handlePrintBarcode({ options }) {
      console.log("[batchShare] 打商品条码", options);
      uni.showToast({ title: "打商品条码", icon: "none" });
    },
    /**
     * 分享选项变更
     */
    handleShareOptionChange({ key, value, options }) {
      console.log("[batchShare] 选项变更:", key, value, options);
    },
    handleSearch() {
      this.$refs.searchProductDialog.open(this.searchForm, (form) => {
        Object.assign(this.searchForm, form);
        // 筛选条件变化：勾选集合必须与新的筛选范围一致
        this.beginAutoFillSelection();
        this.$refs.paging.reload();
      });
    },
  },
  async onLoad(options) {
    // 刷新用户信息，确保头像、昵称可用
    loadUserInfo(this.$get.bind(this), this.$store, {
      uploadUrl: this.uploadsrc,
    });
    if (options.userId) {
      this.userId = options.userId;
      if (options.prefill === "1") {
        const selection = consumeBatchShareSelection(this.userId);
        if (selection) {
          this.prefillProductIds = selection.productIds;
          this.currentLimit = getBatchShareSelectionLimit(selection.productIds.length);
        }
      }
      // 默认加载"综合"类型的商品列表，解决异步问题
      setTimeout(() => {
        this.handleTabChange(0);
      }, 300);
    }
  },
  async onShow() {
    if (this.userId && this.$refs.paging) {
      // 刷新 productIds 再次进入时加载
      if (this.productIds.length > 0) {
        await this.reloadProductIds(this.productIds.length);

        // 剔除 已失效 selectedId
        const productIdSet = new Set(this.productIds);
        this.selectedProductIds.forEach((item) => {
          if (!productIdSet.has(item)) {
            this.selectedProductIds.delete(item);
          }
        });
        this.selectedCount = this.selectedProductIds.size;
      }

      // 刷新 商品列表 每次进入时加载
      let targetPage = 20;
      if (this.productList.length > 0) {
        const pageSize = this.$refs.paging.pageSize;
        targetPage = Math.ceil(this.productList.length / pageSize);
      }
      await this.$refs.paging.refreshToPage(targetPage);
      this.updateGroupedProductsChecked();
    }
  },
};
</script>

<style lang="scss" scoped>
@import "@/style/empty.scss";

.loading-container {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 100rpx 0;

  .loading-text {
    margin-top: 20rpx;
    font-size: 26rpx;
    color: #999;
  }
}

.nav-bar {
  padding: 0 10rpx 0 30rpx;
  margin-top: 20rpx;
  /* 2026-10：搜索框 + 「筛选」入口 + 「搜索」按钮同一行排布 */
  display: flex;
  align-items: center;
  gap: 10rpx;
}

/* 自定义「搜索」按钮：尺寸/字号/颜色对齐 u-search 原来的内置动作（80rpx / 28rpx / #303133） */
.nav-bar-action {
  flex-shrink: 0;
  width: 80rpx;
  text-align: center;
  font-size: 28rpx;
  color: #303133;
  white-space: nowrap;
}

/* 搜索框占满剩余宽度（u-search 自身含右侧「搜索」动作） */
.nav-bar-search {
  flex: 1;
  min-width: 0;
}

/* 「筛选」入口：与店铺页同款，上图标 + 下文字，固定宽度不参与搜索框伸缩 */
.nav-bar-filter {
  flex-shrink: 0;
  width: 62rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4rpx;
  color: #30343b;
}

.nav-bar-filter__icon {
  width: 32rpx;
  height: 32rpx;
  display: block;
}

.nav-bar-filter__label {
  font-size: 20rpx;
  line-height: 24rpx;
  color: #30343b;
  white-space: nowrap;
}

/* 已选筛选条件：文字/图标统一高亮（与店铺页 filter-icon--active 同色） */
.nav-bar-filter--active .nav-bar-filter__label {
  color: #11c784;
  font-weight: 500;
}
.container {
  background: #fff;
  height: 100vh;
  // #ifdef H5
  height: calc(100vh - 44px);
  // #endif
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.tab-bar-row {
  display: flex;
  flex-direction: row;
  align-items: center;
  justify-content: space-between;
  padding: 30rpx;
}

.tab-bar {
  display: flex;
  align-items: center;
  font-size: 30rpx;

  .updownarrow {
    width: 26rpx;
    height: 28rpx;
    // margin-top: 5rpx;
    margin-left: 10rpx;
  }

  text {
    margin-right: 40rpx;
    color: #6c6b6e;

    &.active {
      color: #267aff;
      font-weight: bold;
    }
  }
}

.list {
  width: 50%;
  display: flex;
  justify-content: center;
  flex-wrap: wrap;
}

.shop_list {
  width: 90%;
  height: auto;
  padding: 5px;
  margin: 0 auto;
  margin-top: 10px;
  background-color: #ffffff;
  border-radius: 5px;
  display: flex;
  flex-direction: column;
  align-items: flex-start;
}

.shop_list image {
  width: 100%;
  height: auto;
  border-radius: 5px;
}

.group-list {
  padding: 0 30rpx;
  flex: 1;
  overflow: auto;

  .group {
    margin-bottom: 40rpx;

    .product-row {
      position: relative;
      display: flex;
      flex-direction: row;
      align-items: flex-start;

      .group-title {
        font-size: 28rpx;
        font-weight: bold;
        color: #222;
        width: 64rpx;
        margin-right: 10rpx;
        // margin-top: 10rpx;
      }

      .product-item {
        display: flex;
        flex-direction: column;
        width: calc(100vw - 100rpx); // 减去 checkbox + 间距
        background: #fff;
        padding: 0;
        border: none;
        flex: 1;

        .product-header {
          display: flex;
          flex-direction: row;
          align-items: flex-start;
          justify-content: space-between;
          width: 100%;

          .product-title-main {
            flex: 1;
            font-size: 28rpx;
            color: #222;
            font-weight: 500;
            /* 标题限制两行，超出显示省略号 */
            display: -webkit-box;
            -webkit-box-orient: vertical;
            -webkit-line-clamp: 2;
            overflow: hidden;
            text-overflow: ellipsis;
            white-space: normal;
            word-break: break-all;
            line-height: 40rpx;
            max-height: 80rpx;
            // padding-right: 10rpx;
            box-sizing: border-box;
          }

          .product-header-right {
            flex-shrink: 0;
            display: flex;
            align-items: center;

            .product-time {
              font-size: 22rpx;
              color: #f0a044;
              white-space: nowrap;
            }
          }
        }

        .product-price-row {
          display: flex;
          align-items: center;
          margin-top: 8rpx;

          .product-price {
            color: #e33b2e;
            font-size: 28rpx;
            font-weight: bold;
          }
        }
      }
    }

    .product-actions-row {
      display: inline-flex;
      // flex-direction: row;
      justify-content: space-between;
      align-items: center;

      .product-actions {
        display: flex;
        gap: 8rpx;

        .action {
          color: #267aff;
          font-size: 22rpx;
          cursor: pointer;
        }
      }

      .product-buttons {
        display: flex;
        flex-direction: row;
        align-items: center;

        button {
          font-size: 20rpx;
          height: 48rpx;
          line-height: 48rpx;

          &.save-btn {
            background: #fff;
            color: #267aff;
            border: 2rpx solid #267aff;
            border-radius: 32rpx 0 0 32rpx;
            padding: 0 10rpx;
            margin-left: 10rpx;
            margin-right: -2rpx;
          }

          &.buy-btn {
            background: #267aff;
            color: #fff;
            border: none;
            border-radius: 0 32rpx 32rpx 0;
            padding: 0 32rpx;
          }
        }
      }
    }
  }
}

.container {
  &.is-batch-edit {
    .product-row {
      align-items: center;

      .group-title {
        // position: absolute;
        bottom: 20rpx;
        left: 240rpx;
      }
    }
  }
}

.tab-bar-row {
  display: flex;
  flex-direction: row;
  align-items: center;
  justify-content: space-between;
  padding: 26rpx 30rpx 30rpx 30rpx;

  .tab-bar {
    display: flex;
    align-items: center;
    font-size: 24rpx;

    .updownarrow {
      width: 16rpx;
      height: 16rpx;
      // margin-top: 5rpx;
      margin-left: 10rpx;
    }

    text {
      margin-right: 40rpx;
      color: #999;

      &.active {
        color: #267aff;
      }
    }
  }
}

.page-footer {
  position: relative;
  padding: 15rpx 20rpx env(safe-area-inset-bottom);
  border-top: 1px solid #eee;
  display: flex;
  flex-direction: column;

  .footer-toolbar {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  .footer-left {
    display: flex;
    align-items: center;
    gap: 16rpx;
  }

  .batch-circle-btn {
    width: 48rpx;
    height: 48rpx;
    border-radius: 50%;
    border: 4rpx solid #d0d0d0;
    display: flex;
    align-items: center;
    justify-content: center;
    transition: all 0.25s cubic-bezier(0.4, 0, 0.2, 1);
    background-color: #fff;
    box-sizing: border-box;

    .circle-inner {
      display: contents;
      width: 0;
      height: 0;
      border-radius: 50%;
      transition: all 0.25s cubic-bezier(0.4, 0, 0.2, 1);
    }

    &.active {
      border-color: #267aff;
      background-color: #267aff;
      box-shadow: 0 4rpx 12rpx rgba(38, 122, 255, 0.35);

      .circle-inner {
        width: 100%;
        height: 100%;
        background-color: #fff;
        transform: scale(0);
      }
    }

    &:active {
      transform: scale(0.92);
    }

    &:not(.active):hover {
      border-color: #267aff;
    }
  }

  .select-trigger {
    display: flex;
    align-items: center;
    gap: 8rpx;
    padding: 10rpx 20rpx;
    background-color: #f3f3f3;
    border-radius: 30rpx;
    font-size: 24rpx;
    color: #333;
  }
}

/* ===== 批量分享进度遮罩（2026-10-30 新增，需求「增加界面加载提示」）=====
   微信好友与朋友圈/拼图两条链路共用。层级取 99999，必须高于 u-popup（uview 弹窗层级约 999），
   否则用户点完分享方式后遮罩会被分享面板盖住，等于没有提示。 */
.share-mask {
  position: fixed;
  left: 0;
  top: 0;
  right: 0;
  bottom: 0;
  z-index: 99999;
  padding: 0 60rpx;
  background: rgba(0, 0, 0, 0.45);
  display: flex;
  align-items: center;
  justify-content: center;
}

.share-panel {
  width: 100%;
  max-width: 600rpx;
  padding: 40rpx 36rpx 28rpx;
  border-radius: 24rpx;
  background: #fff;
  box-sizing: border-box;
}

.share-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 24rpx;

  .share-title {
    font-size: 30rpx;
    font-weight: 600;
    color: #1a1a1a;
  }

  .share-count {
    font-size: 26rpx;
    font-weight: 600;
    color: #267aff;
  }
}

.share-bar {
  height: 10rpx;
  border-radius: 6rpx;
  background: #f0f2f5;
  overflow: hidden;

  .share-bar__inner {
    height: 100%;
    border-radius: 6rpx;
    background: linear-gradient(90deg, #267aff, #4ea0ff);
    transition: width 0.25s ease;
  }
}

.share-tip {
  display: block;
  margin-top: 20rpx;
  font-size: 24rpx;
  line-height: 1.5;
  color: #666;
}

.share-stop {
  margin-top: 28rpx;
  height: 72rpx;
  line-height: 72rpx;
  text-align: center;
  font-size: 26rpx;
  color: #666;
  background: #f5f7fa;
  border-radius: 12rpx;
}
</style>
