<template>
    <view class="media-row-content" :style="{ paddingTop: contentPaddingTop }">
        <view class="list-style-media-row" :class="{ 'list-style-media-row--visitor': !isOwnerView }">
            <view class="list-style-media" :data-product-index="groupIndex"
                :data-product-id="getProductNavigationId(group)" @tap.stop="onDetail">
                <ImageCardComponent v-if="getProductMediaCards(group).length" :dataList="getProductMediaCards(group)"
                    @preview="$emit('preview', $event)"></ImageCardComponent>
                <image v-else-if="mainImageUrl" class="list-style-media-fallback" :src="mainImageUrl" mode="aspectFill" lazy-load :fade-show="false" @tap.stop="$emit('preview', 0)"></image>
                <view v-if="isProductOffShelf(group)" class="product-off-shelf product-off-shelf--list">已下架</view>
            </view>
            <view class="list-style-info" :class="{ 'list-style-info--visitor': !isOwnerView }">
                <!-- 多图商品：补上商品描述，展示内容与瀑布式 product-title 一致 -->
                <view v-if="titleText" class="product-title" :data-product-index="groupIndex"
                    :data-product-id="getProductNavigationId(group)" @tap.stop="onDetail"
                    @longpress.stop="onCopy(titleText)">
                    <slot name="description-prefix"></slot>{{ titleText }}
                </view>
                <view v-else-if="getListStyleTitle(group)" class="list-style-title" :data-product-index="groupIndex"
                    :data-product-id="getProductNavigationId(group)" @tap.stop="onDetail"
                    @longpress.stop="onCopy(group.name || group.description)">
                    <slot name="description-prefix"></slot>{{ getListStyleTitle(group) }}
                </view>
                <slot name="marketing"></slot>
                <view v-if="hasVisiblePrice(group)" class="list-style-price">¥{{ getDisplayPriceText(group) }}</view>
                <view v-if="formatListStyleShareTime(group)" class="list-style-share-time">{{
                    formatListStyleShareTime(group) }}</view>
                <view v-if="!hideActions && isOwnerView" class="list-style-owner-actions" @tap.stop>
                    <text class="list-style-owner-action" @tap.stop="onDelete">删除</text>
                    <text class="list-style-owner-action" @tap.stop="onDownload">下载</text>
                    <text v-if="group.status == 1" class="list-style-owner-action" @tap.stop="onTakeOff">下架</text>
                    <text v-if="group.status == 2" class="list-style-owner-action" @tap.stop="onTakeOn">上架</text>
                    <text class="list-style-owner-action" @tap.stop="onSticky">{{ group.isPinned == 1 ? '取顶' : '置顶'
                        }}</text>
                    <text class="list-style-owner-action" @tap.stop="onRefresh">刷新</text>
                    <text class="list-style-owner-action" @tap.stop="onUpdate">编辑</text>
                    <view class="list-style-owner-share" @tap.stop>
                        <QuickShareButton variant="button" :item="group" text="分享" button-class="save-btn"
                            button-style="height: 44rpx; line-height: 40rpx; min-width: 80rpx; padding: 0 16rpx; margin: 0; border-radius: 24rpx; border: 2rpx solid #f1c453; color: #e6a21a; background: #fffaf0; font-size: 22rpx; box-sizing: border-box; flex-shrink: 0;"
                            @click="onQuickShare"></QuickShareButton>
                    </view>
                </view>
                <view v-else-if="!hideActions" class="list-style-inline-actions">
                    <view class="list-style-links">
                        <text class="list-style-link" @tap.stop="onDownload">下载</text>
                    </view>
                    <view class="list-style-action-right">
                        <view class="list-style-btn-group"
                            :class="{ 'list-style-btn-group--single': !isBuyVisible(group) }">
                            <view class="list-style-transfer-btn"
                                :class="{ 'list-style-transfer-btn--single': !isBuyVisible(group) }"
                                @tap.stop="onTransfer">一键转存</view>
                            <view v-if="isBuyVisible(group)" class="list-style-buy-btn" @tap.stop="onBuy">购买</view>
                        </view>
                    </view>
                </view>
            </view>
        </view>
    </view>

</template>

<script>
import ImageCardComponent from "@/subpages/user/components/ProductList/ImageCardComponent.vue";
import QuickShareButton from '@/components/QuickShareButton/QuickShareButton.vue';

export default {
    name: 'ListStyleMediaRow',
    components: {
        ImageCardComponent,
        QuickShareButton
    },
    props: {
        group: {
            type: Object,
            default: null
        },
        isOwnerView: {
            type: Boolean,
            default: false
        },
        groupIndex: {
            type: Number,
            default: 0
        },
        contentPaddingTop: {
            type: String,
            default: '6rpx'
        },
        titleText: {
            type: String,
            default: ''
        },
        // 单图且不带文字的商品：不展示删除/下载等行内操作按钮
        hideActions: {
            type: Boolean,
            default: false
        },
        // 父组件(ProductList)方法的引用集合，由父组件显式传入。
        // 只用 $parent 反查时，组件树关系一旦不完全吻合就会静默取不到，
        // 表现为图片、价格、分享时间、商品 id 整块丢失（而 prop 传进来的标题照常显示）。
        getters: {
            type: Object,
            default: null
        }
    },
    computed: {
        // 展示计算复用父组件(ProductList)的原始方法，逻辑与抽取前完全一致。
        // 优先取父组件显式传入的 getters，取不到时才回退 $parent。
        getProductMediaCards() {
            const fn = this.resolveParentFn('getProductMediaCards');
            return (group) => fn ? fn(group) : [];
        },
        getProductNavigationId() {
            const fn = this.resolveParentFn('getProductNavigationId');
            return (group) => fn ? fn(group) : '';
        },
        getListStyleTitle() {
            const fn = this.resolveParentFn('getListStyleTitle');
            return (group) => fn ? fn(group) : '';
        },
        hasVisiblePrice() {
            const fn = this.resolveParentFn('hasVisiblePrice');
            return (group) => fn ? fn(group) : false;
        },
        getDisplayPriceText() {
            const fn = this.resolveParentFn('getDisplayPriceText');
            return (group) => fn ? fn(group) : '';
        },
        formatListStyleShareTime() {
            const fn = this.resolveParentFn('formatListStyleShareTime');
            return (group) => fn ? fn(group) : '';
        },
        isProductOffShelf() {
            const fn = this.resolveParentFn('isProductOffShelf');
            return (group) => fn ? fn(group) : false;
        },
        isBuyVisible() {
            const fn = this.resolveParentFn('isBuyVisible');
            return (group) => fn ? fn(group) : false;
        },
        getImageUrl() {
            const fn = this.resolveParentFn('getImageUrl');
            return (img) => fn ? fn(img) : (img || '');
        },
        // 兜底主图（group.mainImage）：算不出可用地址时必须返回空串。
        // 否则会以 truthy 走进 v-else-if，渲染出一个没有图、却仍占 160rpx 的空洞。
        mainImageUrl() {
            if (!this.group || !this.group.mainImage) return '';
            const url = this.getImageUrl(this.group.mainImage);
            return typeof url === 'string' ? url.trim() : '';
        }
    },
    methods: {
        // 取父组件方法：显式传入的 getters 优先，$parent 兜底
        resolveParentFn(name) {
            const fromGetters = this.getters && this.getters[name];
            if (typeof fromGetters === 'function') return fromGetters;
            const fromParent = this.$parent && this.$parent[name];
            return typeof fromParent === 'function' ? fromParent : null;
        },
        onDetail(e) {
            // 直接 emit 商品对象，避免依赖事件 currentTarget.dataset（组件内部 tap 可能取不到 dataset）
            this.$emit('detail', this.group);
        },
        onCopy(text) {
            this.$emit('copy', text);
        },
        onDelete() {
            this.$emit('delete', this.group);
        },
        onDownload() {
            this.$emit('download', this.group);
        },
        onTakeOff() {
            this.$emit('take-off', this.group);
        },
        onTakeOn() {
            this.$emit('take-on', this.group);
        },
        onSticky() {
            this.$emit('sticky', this.group);
        },
        onRefresh() {
            this.$emit('refresh', this.group);
        },
        onUpdate() {
            this.$emit('update', this.group);
        },
        onQuickShare() {
            this.$emit('quick-share', this.group);
        },
        onTransfer() {
            this.$emit('transfer', this.group);
        },
        onBuy() {
            this.$emit('buy', this.group);
        }
    }
}
</script>

<style lang="scss" scoped>
.media-row-content {
    display: flex;
    flex-direction: column;
}
.product-off-shelf {
    position: absolute;
    top: 8rpx;
    left: 8rpx;
    z-index: 8;
    min-height: 42rpx;
    padding: 0 14rpx;
    box-sizing: border-box;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    border-radius: 8rpx;
    background: rgba(32, 35, 41, 0.78);
    color: #ffffff;
    font-size: 22rpx;
    line-height: 30rpx;
    white-space: nowrap;
}

.list-style-media-row {
    display: flex;
    align-items: stretch;
    gap: 16rpx;
    min-width: 0;
}

.list-style-media-row--visitor {
    gap: 18rpx;
}

.list-style-media {
    width: 160rpx;
    position: relative;
    flex-shrink: 0;
    border-radius: 8rpx;
    overflow: hidden;
}

.list-style-media-fallback {
    width: 100%;
    height: 160rpx;
    display: block;
}

.list-style-info {
    flex: 1;
    min-width: 0;
    min-height: 160rpx;
    display: flex;
    flex-direction: column;
}

.list-style-info--visitor {
    min-height: 160rpx;
    justify-content: flex-start;
}

.list-style-info--visitor .list-style-title {
    font-size: 28rpx;
    line-height: 40rpx;
    font-weight: 400;
    letter-spacing: 0;
}

.list-style-info--visitor .list-style-price {
    margin-top: 10rpx;
    font-size: 28rpx;
    line-height: 32rpx;
}

.product-title {
    width: 100%;
    min-width: 0;
    box-sizing: border-box;
    font-size: 26rpx;
    line-height: 36rpx;
    color: var(--skin-text, #222);
    white-space: pre-wrap;
    word-break: break-word;
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
}

.list-style-title {
    width: 100%;
    min-width: 0;
    box-sizing: border-box;
    font-size: 28rpx;
    line-height: 40rpx;
    color: var(--skin-text, #727272);
    font-weight: 400;
    letter-spacing: 0;
    white-space: pre-wrap;
    word-break: break-word;
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
    overflow: hidden;
}

.list-style-price {
    margin-top: 6rpx;
    font-size: 30rpx;
    line-height: 36rpx;
    font-weight: 700;
    color: var(--skin-primary, #ff4038);
}

.list-style-share-time {
    margin-top: 2rpx;
    font-size: 22rpx;
    line-height: 28rpx;
    font-weight: 400;
    color: #f0a044;
    white-space: nowrap;
}

.list-style-links {
    flex: 1 1 190rpx;
    display: flex;
    align-items: center;
    gap: 16rpx;
    flex-wrap: wrap;
    min-width: 0;
}

.list-style-link {
    height: 48rpx;
    min-height: 48rpx;
    padding-right: 18rpx;
    box-sizing: border-box;
    display: inline-flex;
    align-items: center;
    color: #267aff;
    font-size: 22rpx;
    line-height: 48rpx;
}

.list-style-link:active,
.list-style-transfer-btn:active,
.list-style-buy-btn:active {
    opacity: 0.72;
}

.list-style-inline-actions {
    position: relative;
    min-height: 48rpx;
    display: flex;
    align-items: center;
    justify-content: space-between;
    flex-wrap: wrap;
    gap: 16rpx;
    width: 100%;
    margin-top: 10rpx;
}

.list-style-media-row .list-style-inline-actions {
    margin-top: auto;
    padding-top: 8rpx;
}

.list-style-media-row--visitor .list-style-inline-actions {
    padding-top: 0;
}

.list-style-owner-actions {
    margin-top: 8rpx;
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 8rpx 12rpx;
    width: 100%;
    min-width: 0;
}

.list-style-owner-share {
    margin-left: auto;
    display: flex;
    align-items: center;
    justify-content: flex-end;
    flex-shrink: 0;
    padding-left: 10rpx;
}

.list-style-media-row .list-style-owner-actions {
    margin-top: auto;
    padding-top: 4rpx;
}

.list-style-owner-action {
    height: 44rpx;
    padding: 0;
    box-sizing: border-box;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    border: none;
    border-radius: 0;
    background: transparent;
    color: var(--skin-text, #202329);
    font-size: 20rpx;
    line-height: 44rpx;
    white-space: nowrap;
    flex-shrink: 0;
}

.list-style-owner-action:active {
    opacity: 0.72;
}

.list-style-action-right {
    display: flex;
    align-items: center;
    justify-content: flex-end;
    flex-shrink: 0;
    height: 48rpx;
    margin-left: auto;
}

.list-style-btn-group {
    height: 48rpx;
    display: flex;
    align-items: center;
    justify-content: flex-end;
    flex-shrink: 0;
    white-space: nowrap;
    box-sizing: border-box;
}

.list-style-transfer-btn {
    height: 48rpx;
    min-width: 0;
    padding: 0 10rpx;
    box-sizing: border-box;
    display: flex;
    align-items: center;
    justify-content: center;
    border: 2rpx solid #aee1e0;
    border-radius: 32rpx 0 0 32rpx;
    color: #6bbfc0;
    background: #f4ffff;
    font-size: 20rpx;
    line-height: 44rpx;
    white-space: nowrap;
}

.list-style-transfer-btn--single {
    border-radius: 32rpx;
}

.list-style-buy-btn {
    height: 48rpx;
    min-width: 0;
    padding: 0 32rpx;
    box-sizing: border-box;
    display: flex;
    align-items: center;
    justify-content: center;
    border: none;
    border-radius: 0 32rpx 32rpx 0;
    color: #ffffff;
    background: #267aff;
    font-size: 20rpx;
    line-height: 48rpx;
    white-space: nowrap;
}
</style>
