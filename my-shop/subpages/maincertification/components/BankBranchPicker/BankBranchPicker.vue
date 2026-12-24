<template>
  <u-popup v-model="show" mode="bottom" @close="onClose" closeable z-index="666">
    <view class="bank-picker-container">
      <!-- 标题 -->
      <view class="picker-title">选择联行号</view>

      <!-- 搜索框 -->
      <view class="search-box">
        <u-icon name="search" size="32" color="#999"></u-icon>
        <input
          class="search-input"
          type="text"
          v-model="keyword"
          placeholder="请输入银行名称或联行号"
          @input="onSearchInput"
          confirm-type="search"
        />
        <u-icon
          v-if="keyword"
          name="close-circle-fill"
          size="32"
          color="#ccc"
          @click="clearKeyword"
        ></u-icon>
      </view>

      <!-- 搜索提示 -->
      <view v-if="!keyword && !searchList.length" class="search-tip">
        <text>请输入银行名称或联行号进行搜索</text>
      </view>

      <!-- 加载中 -->
      <view v-else-if="loading" class="loading-box">
        <u-loading mode="circle" size="48"></u-loading>
        <text class="loading-text">搜索中...</text>
      </view>

      <!-- 无结果 -->
      <view v-else-if="keyword && !searchList.length && !loading" class="empty-box">
        <text>未找到匹配的银行信息</text>
      </view>

      <!-- 搜索结果列表 -->
      <scroll-view v-else scroll-y class="result-list">
        <view
          v-for="item in searchList"
          :key="item.branchCode"
          class="result-item"
          @click="selectItem(item)"
        >
          <view class="branch-name">{{ item.branchName }}</view>
          <view class="branch-code">{{ item.branchCode }}</view>
        </view>
      </scroll-view>
    </view>
    <view class="safe-area-inset-bottom"></view>
  </u-popup>
</template>

<script>
export default {
  name: 'BankBranchPicker',
  data() {
    return {
      show: false,
      keyword: '',
      searchList: [],
      loading: false,
      resolve: null,
      searchTimer: null
    }
  },
  methods: {
    /**
     * 打开选择器
     * @returns {Promise} 返回选中的银行信息
     */
    open() {
      return new Promise((resolve) => {
        this.resolve = resolve
        this.keyword = ''
        this.searchList = []
        this.loading = false
        this.show = true
      })
    },

    /**
     * 关闭弹窗
     */
    onClose() {
      this.show = false
      if (this.resolve) {
        this.resolve(null)
      }
    },

    /**
     * 搜索输入事件（防抖）
     */
    onSearchInput() {
      if (this.searchTimer) {
        clearTimeout(this.searchTimer)
      }

      this.searchTimer = setTimeout(() => {
        this.doSearch()
      }, 300)
    },

    /**
     * 执行搜索
     */
    async doSearch() {
      const keyword = this.keyword.trim()
      if (!keyword) {
        this.searchList = []
        return
      }

      this.loading = true
      try {
        const res = await this.$get('/bank/branch/search', {
          keyword: keyword,
          limit: 20
        }, { showLoading: false })

        if (res.code === 200 || res.success) {
          this.searchList = res.data || []
        } else {
          this.searchList = []
        }
      } catch (error) {
        console.error('[联行号搜索] 搜索失败:', error)
        this.searchList = []
      } finally {
        this.loading = false
      }
    },

    /**
     * 清空关键词
     */
    clearKeyword() {
      this.keyword = ''
      this.searchList = []
    },

    /**
     * 选择银行
     */
    selectItem(item) {
      this.show = false
      if (this.resolve) {
        this.resolve({
          branchCode: item.branchCode,
          branchName: item.branchName,
          bankCode: item.bankCode,
          bankName: item.bankName
        })
      }
    }
  },
  beforeDestroy() {
    if (this.searchTimer) {
      clearTimeout(this.searchTimer)
    }
  }
}
</script>

<style lang="scss" scoped>
.bank-picker-container {
  padding: 0 30rpx;
  padding-bottom: 30rpx;
}

.picker-title {
  font-size: 36rpx;
  font-weight: 500;
  text-align: center;
  padding: 30rpx 0;
  color: #333;
}

.search-box {
  display: flex;
  align-items: center;
  background: #f5f5f5;
  border-radius: 40rpx;
  padding: 16rpx 24rpx;
  margin-bottom: 20rpx;

  .search-input {
    flex: 1;
    margin: 0 16rpx;
    font-size: 28rpx;
    color: #333;
  }
}

.search-tip,
.loading-box,
.empty-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 80rpx 0;
  color: #999;
  font-size: 28rpx;
}

.loading-box {
  .loading-text {
    margin-top: 20rpx;
  }
}

.result-list {
  max-height: 600rpx;
}

.result-item {
  padding: 24rpx 16rpx;
  border-bottom: 1rpx solid #f0f0f0;

  &:active {
    background: #f8f8f8;
  }

  .branch-name {
    font-size: 28rpx;
    color: #333;
    line-height: 1.4;
    margin-bottom: 8rpx;
  }

  .branch-code {
    font-size: 24rpx;
    color: #999;
  }
}
</style>
