<template>
    <view class="product-price-col">
        <view class="product-price" style="display: flex;align-items: center;"
            v-if="!!displayPriceText">
            <text :style="{fontSize: iconFontSize }">￥</text>
            <text :style="{fontSize: priceFontSize }">{{ displayPriceText }}</text>
        </view>
    </view>
</template>
<script>
import { getDisplayPriceText as resolveDisplayPriceText } from '@/utils/price.js';
import {
    getCurrentUserId
} from '@/utils/contact.js';
export default {
    name: 'ProductPrice',
    props: {
        marketingPrice: { type: String, default: '' },
        group: { // 商品
            type: Object,
            default: () => ({})
        },
        priceFontSize: {
            type: String,
            default: '36rpx'
        },
        iconFontSize: {
            type: String,
            default: '24rpx'
        },
        userId: { // 传递过来的店铺用户id
            default: null,
        },
    },
    data() {
        return {
            currentUserId: getCurrentUserId(),
        }
    },
    computed: {
        displayPriceText() {
            if(this.marketingPrice)return this.marketingPrice;
            const item = this.group;
            if (!item) return '';
            if (Object.prototype.hasOwnProperty.call(item, 'displayPrice')) {
                return resolveDisplayPriceText(item, { respectVisibility: true, currentUserId: this.currentUserId, ownerUserId: item.createUserId || this.userId });
            }
            const isOwnerView = !this.userId || String(this.userId) === String(this.currentUserId);
            if (!isOwnerView) {
                const direct = this.extractPriceText(item.displayPrice);
                if (direct) return direct;
            }
            const priorityFields = ['price', 'price2', 'price3', 'price4'];
            for (const field of priorityFields) {
                const text = this.extractPriceText(item[field]);
                if (this.isPositivePriceText(text)) return text;
            }

            const rangeText = this.getPriceRangeFromSpecDetails(item.specDetailList, priorityFields);
            if (rangeText) return rangeText;

            if (!isOwnerView) {
                const fallback = this.extractPriceText(item.price);
                if (fallback) return fallback;
            }
            const direct = this.extractPriceText(item.displayPrice);
            return direct || '';
        },
    },
    methods: {
        extractPriceText(input) {
            if (input === undefined || input === null) return '';
            if (typeof input === 'object') {
                const v = input && input.price !== undefined ? input.price : '';
                if (typeof v === 'object') return '';
                return this.formatPriceValue(v);
            }
            return this.formatPriceValue(input);
        },
        formatPriceValue(value) {
            if (value === undefined || value === null) return '';
            const str = String(value).trim();
            if (!str) return '';
            const num = parseFloat(str);
            if (isNaN(num)) return str;
            if (num == 0) return ''
            return num.toFixed(2);
        },
        parsePriceNumbers(text) {
            if (!text) return [];
            const matches = String(text).match(/[0-9]+(\.[0-9]+)?/g);
            if (!matches) return [];
            return matches.map(s => Number(s)).filter(n => Number.isFinite(n));
        },

        isPositivePriceText(text) {
            const nums = this.parsePriceNumbers(text);
            if (nums.length === 0) return false;
            if (nums.length === 1) return nums[0] > 0;
            const min = Math.min(...nums);
            const max = Math.max(...nums);
            return min > 0 && max > 0;
        },
        formatPriceNumber(n) {
            if (!Number.isFinite(n)) return '';
            if (Number.isInteger(n)) return String(n);
            return String(Math.round(n * 100) / 100).replace(/\.0+$|(\.\d*[1-9])0+$/, '$1');
        },
        getPriceRangeFromSpecDetails(specDetailList, priorityFields) {
            let list = specDetailList;
            if (!list) return '';
            if (typeof list === 'string') {
                try {
                    list = JSON.parse(list);
                } catch (e) {
                    return '';
                }
            }
            if (!Array.isArray(list) || list.length === 0) return '';

            for (const field of priorityFields) {
                const values = list
                    .map(d => Number(d && d[field]))
                    .filter(v => Number.isFinite(v) && v > 0);
                if (values.length === 0) continue;
                const min = Math.min(...values);
                const max = Math.max(...values);
                if (min === max) return this.formatPriceNumber(min);
                const minText = this.formatPriceNumber(min);
                const maxText = this.formatPriceNumber(max);
                if (!minText || !maxText) return '';
                return `${minText}~${maxText}`;
            }
            return '';
        },
    }
        
}
</script>
<style lang="scss" scoped>
.product-price-col {
    display: flex;
    align-items: flex-start;
    justify-content: center;


    .product-price {
        color: #e33b2e;
        font-weight: bold;
    }
}
</style>