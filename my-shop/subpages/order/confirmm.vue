<template>
    <view class="confirm-order-container">
        <!-- 顶部导航栏 -->
        <view class="navbar">
            <view class="back-btn" @click="goBack">
                <image src="https://qaw.wwyxc.xyz/api/files/images/public/arrow-left.png" mode="aspectFit"></image>
            </view>
            <view class="title">确认订单</view>
            <view class="placeholder"></view>
        </view>

        <!-- 收货地址 -->
        <view class="address-section">
            <view class="section-title">收货地址</view>
            <view class="address-content" @click="selectAddress">
                <view class="address-icon">
                    <image src="https://qaw.wwyxc.xyz/api/files/images/public/address.png" mode="aspectFit"></image>
                </view>
                <view class="address-info">
                    <view class="contact-info">
                        <text class="name">{{ address.name }}</text>
                        <text class="phone">{{ address.phone }}</text>
                    </view>
                    <text class="address-detail">{{ address.detail }}</text>
                </view>
                <view class="arrow-right">
                    <image src="https://qaw.wwyxc.xyz/api/files/images/public/right-icon.png" mode="aspectFit"></image>
                </view>
            </view>
        </view>

        <!-- 商品信息 -->
        <view class="product-section">
            <view class="shop-info">
                <image src="https://qaw.wwyxc.xyz/api/files/images/public/shop.png" mode="aspectFit" class="shop-icon"></image>
                <text class="shop-name">{{ product.shopName }}</text>
            </view>
            <view class="product-item">
                <view class="product-image">
                    <image :src="product.image" mode="aspectFit"></image>
                </view>
                <view class="product-info">
                    <text class="product-title">{{ product.title }}</text>
                    <view class="product-spec">
                        <text class="spec-value">{{ product.spec }}</text>
                    </view>
                    <view class="product-price">
                        <text class="price">¥{{ product.price }}</text>
                        <text class="quantity">x{{ product.quantity }}</text>
                    </view>
                </view>
            </view>
        </view>

        <!-- 小计 -->
        <view class="shipping-section">
            <view class="total-info">
                <text class="label">共{{ product.quantity }}件，小计</text>
                <text class="total-price">¥{{ subtotal }}</text>
            </view>
        </view>

        <!-- 备注 -->
        <view class="remark-section">
            <view class="section-title">您想对商家说什么（选填）</view>
            <textarea class="remark-input" placeholder="请输入备注信息" v-model="remark"></textarea>
        </view>

        <!-- 底部提交栏 -->
        <view class="bottom-bar">
            <view class="total-container">
                <text class="total-label">合计</text>
                <text class="total-amount">¥{{ totalAmount }}</text>
            </view>
            <button class="submit-btn" @click="submitOrder">提交订单</button>
        </view>
    </view>
</template>

<script>
import {post} from '../../utils/http.js'
import imageUtil from "@/utils/imageUtil";

export default {
    data() {
        return {
            address: {
                id: null,
                name: '',
                phone: '',
                detail: ''
            },
            product: {
                shopName: '',
                image: '',
                title: '',
                spec: '',
                productId: null,
                skuId: null,
                price: 0,
                quantity: 1
            },
            remark: '',
            subtotal: 0,
            totalAmount: 0,
            orderData: null
        };
    },
    onLoad(options) {
        // 监听地址选择事件
        uni.$on('addressSelected', this.onAddressSelected);

        // 如果有传递过来的订单数据，解析并赋值
        if (options.data) {
            try {
                this.orderData = JSON.parse(decodeURIComponent(options.data));
                // 根据实际需求处理订单数据
                console.log('订单数据:', this.orderData);
                // 更新页面数据
                this.product = {
                    shopName: this.orderData.product?.shop?.name || '',
                    image: this.getImageUrl(this.orderData.product?.images?.[0] || ''),
                    title: this.orderData.product?.name || '',
                    spec: `${this.orderData.selectedColor || ''} ${this.orderData.selectedSize || ''}`.trim() || '',
                    productId: this.orderData.product?.id || null,
                    skuId: this.orderData.product?.skuId || null,
                    price: this.orderData.price || 0,
                    quantity: this.orderData.quantity || 1
                };
                if (this.orderData.address) {
                    this.address = {
                        id: this.orderData.address.id,
                        name: this.orderData.address.name || '',
                        phone: this.orderData.address.phone || '',
                        detail: this.orderData.address.detail || ''
                    };
                }
                this.shippingFee = this.orderData.shippingFee || 0;
                // 重新计算价格
                this.calculatePrice();
                // 验证订单
                this.verifyOrder();
            } catch (error) {
                console.error('解析订单数据失败:', error);
                uni.showToast({
                    title: '数据解析失败',
                    icon: 'none'
                });
            }
        }
    },
    onUnload() {
        // 移除事件监听，避免内存泄漏
        uni.$off('addressSelected', this.onAddressSelected);
    },
    methods: {
        getImageUrl(img) {
            return imageUtil.getImageUrl(img)
        },
        goBack() {
            uni.navigateBack();
        },
        selectAddress() {
            // 跳转到地址选择页面
            uni.navigateTo({
                url: '/subpages/mine/address/address-list?mode=select'
            });
        },
        // 接收选择的地址
        onAddressSelected(address) {
            try {
                this.address = {
                    id: address.id,
                    name: address.name || '',
                    phone: address.mobile || address.phone || '',
                    detail: (address.region && Array.isArray(address.region) ? address.region.join('') : '') + (address.address || '')
                };
                console.log('选择的地址:', this.address);
            } catch (e) {
                console.error('处理选择的地址失败:', e);
                uni.showToast({
                    title: '地址处理失败',
                    icon: 'none'
                });
            }
        },
        calculatePrice() {
            // 计算小计和总计（无运费）
            this.subtotal = this.product.price * this.product.quantity;
            this.totalAmount = this.subtotal;
        },
        // 验证订单
        async verifyOrder() {
            try {
                const dto = {
                    items: [
                        {
                            productId: this.product.productId,
                            skuId: this.product.skuId,
                            productSpec: this.product.spec,
                            quantity: this.product.quantity,
                            price: this.product.price.toString()
                        }
                    ],
                    orderType: 1,
                    buyerRemark: this.remark,
                    addressId: this.address.id,
                    channel: 'MINI_PROGRAM'
                };
                const result = await post('/order/verify', dto, {
                    showLoading: true,
                    loadingText: '验证订单中...'
                });
                console.log('订单验证结果:', result);
            } catch (error) {
                console.error('订单验证失败:', error);
            }
        },
        // 创建订单
        async createOrder() {
            try {
                const dto = {
                    items: [
                        {
                            productId: this.product.productId,
                            skuId: this.product.skuId,
                            productSpec: this.product.spec,
                            quantity: this.product.quantity,
                            price: this.product.price.toString()
                        }
                    ],
                    orderType: 1,
                    buyerRemark: this.remark,
                    addressId: this.address.id,
                    channel: 'MINI_PROGRAM'
                };
                const result = await post('/order/create', dto, {
                    showLoading: true,
                    loadingText: '创建订单中...'
                });
                console.log('订单创建结果:', result);
                return result.data;
            } catch (error) {
                console.error('订单创建失败:', error);
                throw error;
            }
        },
        // 发起支付
        async pay(orderNo) {
            try {
                const request = {
                    orderNo: orderNo,
                    payMethod: 'DOUGONG',
                    scene: 'MINI_PROGRAM'
                };
                const result = await post('/order/pay', request, {
                    showLoading: true,
                    loadingText: '发起支付中...'
                });
                console.log('支付发起结果:', result);
                return result.data;
            } catch (error) {
                console.error('支付发起失败:', error);
                throw error;
            }
        },
        // 提交订单
        async submitOrder() {
            try {
                // 验证地址是否选择
                if (!this.address.id) {
                    uni.showToast({
                        title: '请选择收货地址',
                        icon: 'none'
                    });
                    return;
                }
                // 创建订单
                const orderResponse = await this.createOrder();
                // 发起支付
                const paymentResponse = await this.pay(orderResponse.orderNo);
                // 跳转到支付成功页面
                uni.navigateTo({
                    url: `/pages/order/paySuccess?orderNo=${orderResponse.orderNo}`
                });
            } catch (error) {
                console.error('提交订单失败:', error);
                uni.showToast({
                    title: error.message || '提交订单失败',
                    icon: 'none'
                });
            }
        }
    }
};
</script>

<style scoped>
.confirm-order-container {
    min-height: 100vh;
    background-color: #f5f5f5;
    padding-bottom: 100rpx;
}

/* 顶部导航栏 */
.navbar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    height: 88rpx;
    background-color: #000;
    padding: 0 30rpx;
    color: #fff;
}

.back-btn {
    width: 44rpx;
    height: 44rpx;
    display: flex;
    align-items: center;
    justify-content: center;
}

.back-btn image {
    width: 24rpx;
    height: 24rpx;
    tint-color: #fff;
}

.title {
    font-size: 36rpx;
    font-weight: 600;
}

.placeholder {
    width: 44rpx;
}

/* 收货地址 */
.address-section {
    background-color: #fff;
    padding: 30rpx;
    margin-bottom: 20rpx;
}

.section-title {
    font-size: 28rpx;
    color: #333;
    margin-bottom: 20rpx;
    font-weight: 500;
}

.address-content {
    display: flex;
    align-items: flex-start;
    padding: 20rpx 0;
}

.address-icon {
    width: 40rpx;
    height: 40rpx;
    margin-right: 20rpx;
    margin-top: 10rpx;
}

.address-icon image {
    width: 100%;
    height: 100%;
}

.address-info {
    flex: 1;
}

.contact-info {
    display: flex;
    align-items: center;
    margin-bottom: 10rpx;
}

.name {
    font-size: 30rpx;
    font-weight: 500;
    margin-right: 30rpx;
}

.phone {
    font-size: 30rpx;
    color: #666;
}

.address-detail {
    font-size: 28rpx;
    color: #666;
    line-height: 1.5;
}

.arrow-right {
    width: 20rpx;
    height: 20rpx;
    margin-top: 30rpx;
}

.arrow-right image {
    width: 100%;
    height: 100%;
}

/* 商品信息 */
.product-section {
    background-color: #fff;
    padding: 30rpx;
    margin-bottom: 20rpx;
}

.shop-info {
    display: flex;
    align-items: center;
    margin-bottom: 30rpx;
}

.shop-icon {
    width: 32rpx;
    height: 32rpx;
    margin-right: 10rpx;
}

.shop-name {
    font-size: 28rpx;
    color: #333;
    font-weight: 500;
}

.product-item {
    display: flex;
    align-items: flex-start;
}

.product-image {
    width: 160rpx;
    height: 160rpx;
    margin-right: 20rpx;
    background-color: #f5f5f5;
    border-radius: 8rpx;
    overflow: hidden;
}

.product-image image {
    width: 100%;
    height: 100%;
}

.product-info {
    flex: 1;
    min-height: 160rpx;
    display: flex;
    flex-direction: column;
    justify-content: space-between;
}

.product-title {
    font-size: 28rpx;
    color: #333;
    line-height: 1.4;
    margin-bottom: 10rpx;
    overflow: hidden;
    text-overflow: ellipsis;
    display: -webkit-box;
    -webkit-line-clamp: 2;
    -webkit-box-orient: vertical;
}

.product-spec {
    margin-bottom: 20rpx;
}

.spec-value {
    font-size: 24rpx;
    color: #999;
}

.product-price {
    display: flex;
    align-items: center;
    justify-content: space-between;
}

.price {
    font-size: 32rpx;
    color: #ff4444;
    font-weight: 600;
}

.quantity {
    font-size: 26rpx;
    color: #666;
}

/* 运费和小计 */
.shipping-section {
    background-color: #fff;
    padding: 30rpx;
    margin-bottom: 20rpx;
}

.shipping-info {
    display: flex;
    justify-content: flex-end;
    margin-bottom: 20rpx;
}

.shipping-info .label {
    font-size: 26rpx;
    color: #666;
    margin-right: 10rpx;
}

.shipping-info .value {
    font-size: 26rpx;
    color: #333;
}

.divider {
    height: 1rpx;
    background-color: #eee;
    margin: 20rpx 0;
}

.total-info {
    display: flex;
    justify-content: flex-end;
    align-items: center;
}

.total-info .label {
    font-size: 28rpx;
    color: #666;
    margin-right: 10rpx;
}

.total-price {
    font-size: 32rpx;
    color: #ff4444;
    font-weight: 600;
}

/* 备注 */
.remark-section {
    background-color: #fff;
    padding: 30rpx;
    margin-bottom: 20rpx;
}

.remark-input {
    width: 100%;
    min-height: 120rpx;
    padding: 20rpx;
    border: 1rpx solid #eee;
    border-radius: 8rpx;
    font-size: 28rpx;
    color: #333;
    box-sizing: border-box;
}

/* 底部提交栏 */
.bottom-bar {
    position: fixed;
    bottom: 0;
    left: 0;
    right: 0;
    height: 100rpx;
    background-color: #fff;
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 0 30rpx;
    box-shadow: 0 -2rpx 10rpx rgba(0, 0, 0, 0.05);
}

.total-container {
    display: flex;
    align-items: center;
}

.total-label {
    font-size: 28rpx;
    color: #666;
    margin-right: 10rpx;
}

.total-amount {
    font-size: 36rpx;
    color: #ff4444;
    font-weight: 600;
}

.submit-btn {
    width: 240rpx;
    height: 72rpx;
    background-color: #000;
    color: #fff;
    font-size: 30rpx;
    border-radius: 36rpx;
    display: flex;
    align-items: center;
    justify-content: center;
}
</style>
