<template>
    <view>
        <u-popup v-model="show" mode="bottom" closeable @close="handleCancel">
            <view class="dialog-container">
                <!-- 标题 -->
                <view class="dialog-title">选择来源</view>

                <!-- 搜索框：2026-10 改为服务端搜索（供货商可能很多，不能只过滤已加载的一页） -->
                <view class="search-container">
                    <u-search v-model="searchKeyword" placeholder="搜索供货商" @search="handleSearch" @custom="handleSearch"
                        @clear="handleSearchClear" height="60" :clearabled="true" shape="round">
                    </u-search>
                </view>

                <!-- 来源列表（供货商） -->
                <scroll-view scroll-y class="source-list" :lower-threshold="80" @scrolltolower="handleScrollToLower">
                    <view v-if="displayList.length > 0">
                        <view v-for="(user, index) in displayList" :key="user.sourceKey || index" class="source-item"
                            :data-index="index" @click="handleSourceClick">
                            <view class="user-info">
                                <image :src="resolveAvatar(user)" mode="aspectFill" class="avatar">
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

                    <!-- 加载中 / 没有更多 -->
                    <view v-if="loading" class="list-loading">
                        <u-loading mode="circle" size="28" color="#3475f5"></u-loading>
                        <text class="list-loading__text">加载中...</text>
                    </view>
                    <view v-else-if="displayList.length > 0 && !hasMore" class="list-end">
                        <text>没有更多供货商了</text>
                    </view>

                    <!-- 空状态 -->
                    <view v-if="!loading && displayList.length === 0" class="empty-state">
                        <u-icon name="account" size="100" color="#ccc"></u-icon>
                        <text class="empty-text">
                            {{ searchKeyword ? '未找到匹配的供货商' : '暂无供货商' }}
                        </text>
                        <!-- 2026-10-29：「去供货商列表」跳到的是**登录用户自己**的供货商页，
                             只有在"筛自己的商品"（未指定店铺，scope=自己）时才给这个入口；
                             浏览别人店铺时该按钮语义错误，直接隐藏。 -->
                        <view v-if="!searchKeyword && !isShopScoped" class="empty-action" @click="goToSupplierPage">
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
import { uploadUrl } from '@/utils/BaseUrl';

/**
 * 来源选择对话框
 *
 * 2026-10 甲方修正：来源候选不再取「关注列表」，改为取「供货商列表」
 * （GET /customer/tag/suppliers，与供货商页面同一接口），并与商品编辑页的
 * 来源字段（product.sourceUserId = [{ id, nickname }]）保持同一口径。
 *
 * 交互约定：
 *   1. open(已选列表) 返回 Promise：确定 -> 返回新选择；取消/关闭 -> 返回原选择。
 *   2. 数据由本组件自己按页拉取，搜索走服务端 searchWords，滚动到底继续加载；
 *      调用方若显式传入 sourceList（外部已备好候选），则优先使用该列表，便于复用。
 *   3. 选中项统一存 { id, userId, nickname, avatarUrl, memo }，
 *      其中 id/userId 都是供货商用户 id，供上层生成 sourceUserId。
 */
export default {
    props: {
        // 外部可选的候选列表：有值时不再自己请求接口（保持组件可复用）
        sourceList: {
            type: Array,
            default: () => []
        },
        /**
         * 【2026-10-29 新增｜来源候选必须按"被浏览店铺"取数】
         * 目标店铺主用户 id（只在没有 shopLink 时使用）：非空则请求
         * /customer/tag/suppliers?userId=（需登录），拿到的是该店铺商品用过的来源。
         * 为空时保持旧行为（后端按登录用户聚合），供货商页等老调用方不受影响。
         */
        targetUserId: {
            type: [String, Number],
            default: ''
        },
        /**
         * 【2026-10-29 新增｜来源候选必须按"被浏览店铺"取数】
         * 被浏览店铺的公开链接标识。非空时优先走公开接口
         * GET /public/shop/{shopLink}/suppliers（匿名可读，口径 = 该店商品来源），
         * 这样分享进店的访客也能筛到这家店真实的来源，而不是自己商品里的供货商。
         */
        shopLink: {
            type: String,
            default: ''
        }
    },
    data() {
        return {
            show: false,
            resolve: null,
            searchKeyword: '',
            selectedSources: [],
            originalSelected: [],
            // 自己拉取的供货商列表
            suppliers: [],
            page: 1,
            size: 20,
            total: 0,
            hasMore: true,
            loading: false,
            // 本次请求的序号：搜索/重置时丢弃过期响应，避免旧结果覆盖新结果
            requestSeq: 0
        };
    },
    computed: {
        /**
         * 【2026-10-29 新增】当前是否处于"按被浏览店铺取数"模式。
         *
         * 传了 shopLink 或 targetUserId 即为 true：此时候选来自该店铺商品用过的来源，
         * 与"登录用户自己的供货商列表"无关，因此不能再给「去供货商列表」这种
         * 跳到自己供货商页的入口（会误导，也会让人以为看的是自己的数据）。
         */
        isShopScoped() {
            const shopLink = String(this.shopLink || '').trim();
            const target = this.targetUserId;
            return !!shopLink || (target !== '' && target !== null && target !== undefined);
        },
        /**
         * 实际展示的候选列表：
         * - 外部传了 sourceList：用外部数据，并按关键词本地过滤（兼容旧调用方）；
         * - 没传：用自己拉到的供货商，服务端已按 searchWords 过滤，直接展示。
         */
        displayList() {
            const external = Array.isArray(this.sourceList) && this.sourceList.length > 0;
            const list = external ? this.sourceList : this.suppliers;
            const keyword = String(this.searchKeyword || '').trim().toLowerCase();
            if (!external || !keyword) return list || [];
            return (list || []).filter(user => {
                const nickname = String(user.nickname || '').toLowerCase();
                const memo = String(user.memo || '').toLowerCase();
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

                // 外部已给候选时不需要再请求；否则拉第一页供货商
                if (!(Array.isArray(this.sourceList) && this.sourceList.length > 0)) {
                    this.reloadSuppliers();
                }
            });
        },

        /**
         * 【2026-10-29 新增】决定"到哪个接口取来源候选"。
         *
         * 三种情况（优先级从高到低）：
         *   1) 传了 shopLink → 公开接口 GET /public/shop/{shopLink}/suppliers。
         *      口径 = 该店铺商品用过的来源，匿名可读，访客/分享进店也能筛；
         *   2) 没 shopLink 但传了 targetUserId → 老接口 GET /customer/tag/suppliers?userId=。
         *      需登录；后端按该 userId 聚合，等价于"这家店的来源"；
         *   3) 都没传 → 老接口不带 userId，后端仍按登录用户聚合（老调用方行为不变）。
         *
         * 返回值里的 targetUserId 仅在没有 shopLink 时才需要作为 query 传给后端。
         * @returns {{url: string, targetUserId: (String|Number|'')}}
         */
        resolveSupplierRequest() {
            const shopLink = String(this.shopLink || '').trim();
            if (shopLink) {
                return {
                    url: `/public/shop/${encodeURIComponent(shopLink)}/suppliers`,
                    targetUserId: ''
                };
            }
            const target = this.targetUserId;
            const hasTarget = target !== '' && target !== null && target !== undefined;
            return {
                url: '/customer/tag/suppliers',
                targetUserId: hasTarget ? target : ''
            };
        },

        /**
         * 拉取供货商列表。
         * @param {Boolean} reset true=从第一页重新拉（搜索/首次打开），false=追加下一页
         */
        async fetchSuppliers(reset) {
            // 翻页请求要防重；搜索/重置必须能打断上一次请求（否则搜索会被 loading 挡掉）
            if (!reset && this.loading) return;
            const seq = ++this.requestSeq;
            this.loading = true;
            if (reset) {
                this.page = 1;
                this.hasMore = true;
            }
            try {
                // 2026-10-29：接口与 userId 由 resolveSupplierRequest 按"是否指定店铺"决定，
                // 两个接口返回结构一致（list/total/page/size/totalPages），下面解析逻辑不用改。
                const request = this.resolveSupplierRequest();
                const params = {
                    page: this.page,
                    size: this.size,
                    searchWords: String(this.searchKeyword || '').trim()
                };
                if (request.targetUserId !== '') params.userId = request.targetUserId;
                const res = await this.$get(request.url, params, {
                    showLoading: false,
                    showError: false
                });
                // 过期响应（期间又搜索/重置过）直接丢弃
                if (seq !== this.requestSeq) return;
                const data = (res && res.data) || {};
                const list = Array.isArray(data.list) ? data.list : [];
                const normalized = list.map(item => this.normalizeSupplier(item));
                this.suppliers = reset ? normalized : this.suppliers.concat(normalized);
                this.total = Number(data.total) || this.suppliers.length;
                this.hasMore = normalized.length >= this.size && this.suppliers.length < this.total;
                if (normalized.length < this.size) this.hasMore = false;
            } catch (error) {
                console.error('[来源选择] 加载供货商列表失败:', error);
                if (reset) this.suppliers = [];
                this.hasMore = false;
            } finally {
                if (seq === this.requestSeq) this.loading = false;
            }
        },

        /** 重新从第一页拉取（打开弹窗/搜索/清空搜索时调用） */
        reloadSuppliers() {
            this.suppliers = [];
            return this.fetchSuppliers(true);
        },

        /**
         * 供货商条目规范化：
         * 接口字段是 nickname/nickName、avatarName、memo，这里统一成弹窗内部使用的结构，
         * 并把 avatarName 拼成可访问的头像地址（口径与供货商页面一致）。
         */
        normalizeSupplier(item) {
            const raw = item || {};
            const id = raw.id != null ? raw.id : (raw.userId != null ? raw.userId : raw.user_id);
            const nickname = raw.nickname || raw.nickName || raw.name || raw.username || '未命名';
            const avatarName = raw.avatarName || raw.avatar || raw.avatarUrl || raw.userAvatar || '';
            return {
                id,
                userId: id,
                nickname,
                memo: raw.memo || raw.signature || '',
                avatarUrl: this.buildAvatarUrl(avatarName),
                // key 用于列表渲染，避免同名/空 id 时复用错节点
                sourceKey: `${id != null ? id : 'x'}-${nickname}`
            };
        },

        /** avatarName 可能是相对路径（含 /uploads/），统一拼成完整地址 */
        buildAvatarUrl(avatarName) {
            if (!avatarName) return '/static/default-avatar.png';
            const value = String(avatarName);
            if (/^https?:\/\//i.test(value)) return value;
            const cleanPath = value.replace(/\/uploads\//g, '');
            return `${uploadUrl}${cleanPath}`;
        },

        /** 头像兜底：老数据可能只带 avatar/userAvatar */
        resolveAvatar(user) {
            if (!user) return '/static/default-avatar.png';
            return user.avatarUrl || user.avatar || user.userAvatar || '/static/default-avatar.png';
        },

        /**
         * 处理来源项点击（使用 data-index 方式）
         */
        handleSourceClick(e) {
            const index = e && e.currentTarget && e.currentTarget.dataset
                ? e.currentTarget.dataset.index
                : undefined;
            if (index === undefined || index === null) return;
            const user = this.displayList[index];
            this.toggleSource(user);
        },

        /**
         * 切换来源选中状态
         */
        toggleSource(user) {
            if (!user) return;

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
                item => String(item.userId || item.id || item._id) === String(userId)
            );

            if (index > -1) {
                this.selectedSources.splice(index, 1);
            } else {
                this.selectedSources.push({
                    userId: userId,
                    id: userId,
                    nickname: nickname,
                    avatar: user.avatarUrl || user.avatar || user.userAvatar,
                    memo: user.memo
                });
            }
        },

        /**
         * 判断是否已选中
         */
        isSelected(user) {
            if (!user) return false;
            const userId = user.userId || user.id || user._id;
            if (!userId) return false;
            return this.selectedSources.some(
                item => String(item.userId || item.id || item._id) === String(userId)
            );
        },

        /**
         * 搜索：走服务端 searchWords，重置到第一页
         */
        handleSearch() {
            if (Array.isArray(this.sourceList) && this.sourceList.length > 0) return;
            this.reloadSuppliers();
        },

        /**
         * 清除搜索：恢复完整列表
         */
        handleSearchClear() {
            this.searchKeyword = '';
            if (Array.isArray(this.sourceList) && this.sourceList.length > 0) return;
            this.reloadSuppliers();
        },

        /** 滚动到底：继续加载下一页供货商 */
        handleScrollToLower() {
            if (Array.isArray(this.sourceList) && this.sourceList.length > 0) return;
            if (!this.hasMore || this.loading) return;
            this.page += 1;
            this.fetchSuppliers(false);
        },

        /**
         * 确认选择
         */
        handleConfirm() {
            this.show = false;
            if (this.resolve) {
                this.resolve(this.selectedSources);
                this.resolve = null;
            }
        },

        /**
         * 取消选择：返回打开时的原始选择，避免上层误以为清空
         */
        handleCancel() {
            this.show = false;
            if (this.resolve) {
                this.resolve(this.originalSelected);
                this.resolve = null;
            }
        },

        /**
         * 空态按钮：去供货商列表页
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

/* 未选中态的空心圆：与勾选图标同尺寸，避免选中/取消时行高跳动 */
.checkbox-empty {
    width: 40rpx;
    height: 40rpx;
    border: 2rpx solid #c8c9cc;
    border-radius: 50%;
    box-sizing: border-box;
}

.list-loading {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 10rpx;
    padding: 20rpx 0;

    .list-loading__text {
        font-size: 24rpx;
        color: #999;
    }
}

.list-end {
    padding: 20rpx 0;
    text-align: center;
    font-size: 24rpx;
    color: #bbb;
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
