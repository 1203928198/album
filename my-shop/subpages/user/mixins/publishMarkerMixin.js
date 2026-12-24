const LAST_PUBLISH_MARKER_KEY = "__album_last_publish_marker__";
const LAST_PUBLISH_MARKER_MAX_AGE = 24 * 60 * 60 * 1000;

export default {
  data() {
    return {
      markerReadyToConsume: false,
      markerScrollTimer: null,
    };
  },

  beforeDestroy() {
    if (this.markerScrollTimer) {
      clearTimeout(this.markerScrollTimer);
      this.markerScrollTimer = null;
    }
  },

  methods: {
    getMarkerNavId(item) {
      if (!item) return "";
      return (
        item.id ||
        item.productId ||
        item.product_id ||
        item.relaId ||
        item.rela_id ||
        ""
      );
    },

    readLastPublishMarker() {
      try {
        const marker = uni.getStorageSync(LAST_PUBLISH_MARKER_KEY);
        return marker && typeof marker === "object" ? marker : null;
      } catch (error) {
        return null;
      }
    },

    removeLastPublishMarker() {
      try {
        uni.removeStorageSync(LAST_PUBLISH_MARKER_KEY);
      } catch (error) {
        // Storage cleanup is best-effort.
      }
    },

    async consumeLastPublishMarker() {
      if (!this.isOwner || this.activeTab !== "product") return false;
      const marker = this.readLastPublishMarker();
      if (!marker || marker.productId === undefined || marker.productId === null) return false;

      const publishedAt = Number(marker.publishedAt);
      if (Number.isFinite(publishedAt) && publishedAt > 0 && Date.now() - publishedAt > LAST_PUBLISH_MARKER_MAX_AGE) {
        this.removeLastPublishMarker();
        return false;
      }

      const productId = String(marker.productId);
      const index = await this.locateProductInList(productId);
      // 商品可能尚未进入分页接口的缓存。定位失败时保留标记，下一次打开相册继续重试。
      if (index < 0) return false;

      this.applyPublishMarker(productId);
      this.removeLastPublishMarker();
      return true;
    },

    findProductIndex(productId) {
      const list = Array.isArray(this.dynamicList) ? this.dynamicList : [];
      return list.findIndex(
        item => item && String(this.getMarkerNavId(item)) === productId
      );
    },

    async locateProductInList(productId) {
      let index = this.findProductIndex(productId);
      if (index >= 0) return index;

      // 发布后列表接口可能有短暂缓存，直接按商品 ID补拉一次，避免必须等下一次刷新。
      if (typeof this.prependSingleProduct === "function") {
        try {
          const patched = await this.prependSingleProduct(productId);
          if (patched) {
            index = this.findProductIndex(productId);
            if (index >= 0) return index;
          }
        } catch (error) {
          // 直接补拉失败时继续走分页查找。
        }
      }

      const maxPages = 20;
      let pages = 0;
      while (
        index < 0 &&
        pages < maxPages &&
        this.hasMore &&
        !this.isLoading
      ) {
        const previousLength = Array.isArray(this.dynamicList)
          ? this.dynamicList.length
          : 0;
        this.pageNo += 1;
        await this.shopList(
          this.currentSortType,
          this.currentPriceAscending,
          true
        );
        const currentLength = Array.isArray(this.dynamicList)
          ? this.dynamicList.length
          : 0;
        if (currentLength <= previousLength) break;
        index = this.findProductIndex(productId);
        pages += 1;
      }
      return index;
    },

    applyPublishMarker(productId) {
      this.highlightProductId = productId;
      const targetId = "prod-" + productId;
      let attempt = 0;
      const maxAttempts = 12;
      const scrollToTarget = () => {
        attempt += 1;
        this.scrollIntoViewId = "";
        this.$nextTick(() => {
          this.scrollIntoViewId = targetId;
        });
        if (attempt < maxAttempts) {
          setTimeout(scrollToTarget, 250);
        }
      };

      this.$nextTick(scrollToTarget);
      if (this.markerScrollTimer) clearTimeout(this.markerScrollTimer);
      this.markerScrollTimer = setTimeout(() => {
        this.markerScrollTimer = null;
        if (this.scrollIntoViewId === targetId) this.scrollIntoViewId = "";
      }, 4200);
    },
  },
};
