<template>
    <view>
        <u-popup v-model="show" mode="bottom" closeable @close="handleCancel">
            <view class="dialog-container">
                <!-- 标题 -->
                <view class="dialog-title">选择来源</view>

                <!-- 搜索框 -->
                <view class="search-container">
                    <u-search v-model="searchKeyword" placeholder="搜索供货商" @search="handleSearch" @custom="handleSearch"
                        @clear="handleSearchClear" height="60" :clearabled="true" shape="round">
                    </u-search>
                </view>

                <!-- 来源列表 -->
                <scroll-view scroll-y class="source-list">
                    <view v-if="filteredFollowingList.length > 0">
                        <view v-for="(user, index) in filteredFollowingList" :key="index" class="source-item"
                            :data-index="index" @click="handleSourceClick">
                            <view class="user-info">
                                <image :src="resolveAvatar(user)"
                                    mode="aspectFill" class="avatar">
                                </image>
                                <view class="user-details">
                                    <text class="nickname">{{ user.nickname }}</text>
                                    <text v-if="user.memo" class="memo">{{ user.memo }}</text>
                                </view>
                            </view>
                            <view class="checkbox">
                                <u-icon v-if="isSelected(user)" name="checkbox-mark" color="#3475f5" size="40"></u-icon>
                                <view v-else class="checkbox-empty"></view>
                            </view>
                        </view>
                    </view>

                    <!-- 空状态 -->
                    <view v-else class="empty-state">
                        <u-icon name="account" size="100" color="#ccc"></u-icon>
                        <text class="empty-text">
                            {{ searchKeyword ? '未找到匹配的供货商' : '暂无供货商' }}
                        </text>
                        <view v-if="!searchKeyword" class="empty-action" @click="goToSupplierPage">
                            <text>去供货商列表</text>
                        </view>
                    </view>
                </scroll-view>

                <!-- 底部操作栏 -->
                <view class="footer">
                    <view class="selected-count">
                        已选择 {{ selectedSources.length }} 个来源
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
// 2026-10 甲方修正：来源候选改为「供货商列表」，头像用 avatarName 拼接完整地址需要 uploadUrl
import { uploadUrl } from '@/utils/BaseUrl';

/**
 * 来源选择对话框
 * 用于商品发布时选择商品来源（供货商）
 *
 * @author Claude - P0 #15修复
 * @date 2025-12-11
 */
export default {
    props: {
        // 传入来源（供货商）候选列表；由 addProduct 的 loadFollowData 提供
        followingList: {
            type: Array,
            default: () => []
        }
    },
    data() {
        return {
            show: false,
            resolve: null,
            searchKeyword: '',
            selectedSources: [],
            originalSelected: [], // 保存打开对话框时的选中状态
            // 头像地址前缀：模板里无法直接访问 import 的常量，挂到 data 上供 resolveAvatar 使用
            uploadUrl
        };
    },
    computed: {
        /**
         * 过滤后的关注列表
         */
        filteredFollowingList() {
            if (!this.searchKeyword) {
                return this.followingList || [];
            }

            const keyword = this.searchKeyword.toLowerCase();
            return (this.followingList || []).filter(user => {
                const nickname = (user.nickname || '').toLowerCase();
                const memo = (user.memo || '').toLowerCase();
                return nickname.includes(keyword) || memo.includes(keyword);
            });
        }
    },
    methods: {
        /**
         * 打开对话框
         * @param {Array} currentSelected - 当前已选中的来源列表
         * @returns {Promise} 返回用户选择的来源列表
         */
        open(currentSelected = []) {
            return new Promise((resolve) => {
                this.resolve = resolve;
                this.selectedSources = JSON.parse(JSON.stringify(currentSelected || []));
                this.originalSelected = JSON.parse(JSON.stringify(currentSelected || []));
                this.searchKeyword = '';
                this.show = true;

                console.log('[来源选择] 打开对话框，当前选中:', this.selectedSources);
            });
        },

        /**
         * 处理来源项点击（使用 data-index 方式）
         */
        handleSourceClick(e) {
            console.log('[来源选择] handleSourceClick 事件:', e);
            console.log('[来源选择] event.currentTarget.dataset:', e.currentTarget.dataset);

            const index = e.currentTarget.dataset.index;
            console.log('[来源选择] 点击的索引:', index);

            if (index === undefined || index === null) {
                console.error('[来源选择] 无法获取索引');
                return;
            }

            const user = this.filteredFollowingList[index];
            console.log('[来源选择] 通过索引获取的用户:', user);

            this.toggleSource(user);
        },

        /**
         * 切换来源选中状态
         */
        toggleSource(user) {
            // ✅ 防御性检查：确保 user 对象存在
            if (!user) {
                console.error('[来源选择] toggleSource 收到空对象');
                return;
            }

            // ✅ 调试：打印完整的 user 对象
            console.log('[来源选择] toggleSource 收到的对象:', JSON.stringify(user));

            // ✅ 兼容多种ID字段：userId, id, _id
            const userId = user.userId || user.id || user._id;
            const nickname = user.nickname || user.name || user.username || '未命名';

            if (!userId) {
                console.error('[来源选择] user 对象缺少ID字段:', user);
                uni.showToast({
                    title: '数据格式错误',
                    icon: 'none'
                });
                return;
            }

            const index = this.selectedSources.findIndex(
                item => {
                    const itemId = item.userId || item.id || item._id;
                    return itemId === userId;
                }
            );

            if (index > -1) {
                // 已选中，取消选中
                this.selectedSources.splice(index, 1);
                console.log('[来源选择] 取消选中:', nickname);
            } else {
                // 未选中，添加选中
                this.selectedSources.push({
                    userId: userId,
                    id: userId,
                    nickname: nickname,
                    avatar: user.avatar || user.userAvatar,
                    memo: user.memo
                });
                console.log('[来源选择] 选中:', nickname);
            }
        },

        /**
         * 判断用户是否已选中
         */
        isSelected(user) {
            if (!user) return false;

            const userId = user.userId || user.id || user._id;
            if (!userId) return false;

            return this.selectedSources.some(
                item => {
                    const itemId = item.userId || item.id || item._id;
                    return itemId === userId;
                }
            );
        },

        /**
         * 搜索处理
         */
        handleSearch() {
            console.log('[来源选择] 搜索关键词:', this.searchKeyword);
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
            console.log('[来源选择] 确认选择:', this.selectedSources);
            this.show = false;
            if (this.resolve) {
                this.resolve(this.selectedSources);
                this.resolve = null;
            }
        },

        /**
         * 取消选择
         */
        handleCancel() {
            console.log('[来源选择] 取消选择');
            this.show = false;
            if (this.resolve) {
                this.resolve(this.originalSelected); // 返回原始选中状态
                this.resolve = null;
            }
        },

        /**
         * 空态按钮：跳转到供货商列表页（2026-10 来源已改为供货商口径）
         */
        goToSupplierPage() {
            this.show = false;
            if (this.resolve) {
                this.resolve(this.originalSelected);
                this.resolve = null;
            }

            uni.navigateTo({
                url: '/subpages/supplier/supplier'
            });
        },

        /**
         * 头像兜底：供货商条目可能只有 avatarName（相对路径），
         * 这里统一补成完整地址，避免列表出现空白头像。
         */
        resolveAvatar(user) {
            if (!user) return '/static/default-avatar.png';
            if (user.avatarUrl) return user.avatarUrl;
            if (user.userAvatar || user.avatar) return user.userAvatar || user.avatar;
            const avatarName = user.avatarName || '';
            if (!avatarName) return '/static/default-avatar.png';
            const value = String(avatarName);
            if (/^https?:\/\//i.test(value)) return value;
            return `${this.uploadUrl}${value.replace(/\/uploads\//g, '')}`;
        }
    }
};
</script>

<style lang="scss" scoped>
.dialog-container {
    background-color: #fff;
    border-radius: 16rpx 16rpx 0 0;
    padding: 0 24rpx;
    max-height: 80vh;
    display: flex;
    flex-direction: column;
}

.dialog-title {
    font-size: 28rpx;
    font-weight: bold;
    text-align: center;
    padding: 24rpx 0;
    border-bottom: 1rpx solid #eee;
}

.search-container {
    padding: 16rpx 0;
}

.source-list {
    flex: 1;
    min-height: 320rpx;
    max-height: 640rpx;
}

.source-item {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 16rpx;
    border-bottom: 1rpx solid #f5f5f5;
    transition: background-color 0.3s;

    &:active {
        background-color: #f8f8f8;
    }
}

.user-info {
    flex: 1;
    display: flex;
    align-items: center;
    gap: 16rpx;
}

.avatar {
    width: 70rpx;
    height: 70rpx;
    border-radius: 50%;
    flex-shrink: 0;
}

.user-details {
    flex: 1;
    display: flex;
    flex-direction: column;
    gap: 6rpx;
}

.nickname {
    font-size: 26rpx;
    color: #333;
    font-weight: 500;
}

.memo {
    font-size: 22rpx;
    color: #999;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
}

.checkbox {
    margin-left: 16rpx;
}

.checkbox-empty {
    width: 40rpx;
    height: 40rpx;
    border: 2rpx solid #c8c9cc;
    border-radius: 50%;
    box-sizing: border-box;
}

.empty-state {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    padding: 80rpx 0;

    .empty-text {
        margin-top: 16rpx;
        font-size: 26rpx;
        color: #999;
    }

    .empty-action {
        margin-top: 24rpx;
        padding: 12rpx 32rpx;
        background-color: #3475f5;
        color: #fff;
        font-size: 26rpx;
        border-radius: 40rpx;
    }
}

.footer {
    padding: 16rpx 0;
    border-top: 1rpx solid #eee;
    background-color: #fff;
}

.selected-count {
    font-size: 26rpx;
    color: #666;
    margin-bottom: 16rpx;
    text-align: center;
}

.footer-buttons {
    display: flex;
    gap: 16rpx;

    .button {
        flex: 1;
    }
}

.safe-area-inset-bottom {
    height: env(safe-area-inset-bottom);
}
</style>
