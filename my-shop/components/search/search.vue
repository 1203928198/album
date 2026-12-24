<template>
    <view class="search-wrapper">
        <view class="search-input-wrapper">
            <uni-icons type="search" size="20" color="#bbb" class="search-icon" @click="to_search" />
            <input class="search-input" placeholder="搜索" @focus="searchFocus" @confirm="to_search"
                v-model="searchValue" />
        </view>
        <text class="search-cancel" @click="searchBlur">取消</text>
    </view>
</template>
<script>
export default {
    data() {
        return {
            searchValue: '',
        }
    }
}
</script>
<style>
.search-wrapper {
    height: 60rpx;
    width: 100%;
    display: flex;
    align-items: center;
    margin-top: 26rpx;
    justify-content: space-between;
}

.search-icon {
    margin-right: 12rpx;
}

.search-input-wrapper {
    height: 100%;
    border: 1rpx solid #007aff;
    border-radius: 32rpx;
    display: flex;
    align-items: center;
    width: 85%;
    padding-left: 16rpx;
}

.search-content {
    background-color: #fff;
    height: 100vh;
}

.search-history-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 20rpx;
}

.search-history-list {
    display: flex;
    flex-wrap: wrap;
    padding: 20rpx;
}

.search-history-item {
    padding: 10rpx;
    background-color: #f5f5f5;
    border-radius: 10rpx;
    margin: 10rpx;
}
</style>