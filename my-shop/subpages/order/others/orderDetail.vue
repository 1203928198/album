<template>
  <view class="order-detail-container">
    <!-- 加载中 -->
    <view v-if="loading" class="loading-container">
      <u-loading mode="circle"></u-loading>
      <text class="loading-text">加载中...</text>
    </view>

    <!-- 订单内容 -->
    <view v-else>
      <!-- 顶部状态栏 -->
      <view class="status-header" :class="statusClass">
        <view class="status-info">
          <text class="status-title">{{ statusTitle }}</text>
          <text class="status-desc">{{ statusDesc }}</text>
        </view>
        <!-- 倒计时（待付款状态） -->
        <text v-if="order.orderStatus === 0 && countdownText" class="countdown">
          {{ countdownText }}后订单将自动关闭
        </text>
        <!-- 售后处理倒计时（退款/退货申请中状态） -->
        <text v-if="(order.orderStatus === 5 || order.orderStatus === 8) && order.refundStatus !== 6 && refundHandleCountdown" class="countdown">
          卖家需在 {{ refundHandleCountdown }} 内处理，超时将自动退款
        </text>
        <!-- 退款倒计时（退款中状态） -->
        <text v-if="order.orderStatus === 6 && !isSeller" class="countdown">
          {{ refundCountdownText }}后卖家未处理，将自动退款
        </text>
        <!-- 自动确认收货倒计时（待收货状态） -->
        <text v-if="order.orderStatus === 2 && autoConfirmText" class="countdown">
          {{ autoConfirmText }}后将自动确认收货
        </text>
        <!-- 退货确认收货倒计时（退货中且买家已提交退货单号） -->
        <text v-if="order.orderStatus === 9 && order.returnExpressNo && returnConfirmCountdown" class="countdown">
          {{ isSeller
            ? '请在 ' + returnConfirmCountdown + ' 内确认收货，超时将自动退款给买家'
            : '卖家需在 ' + returnConfirmCountdown + ' 内确认收货，超时将自动退款' }}
        </text>
      </view>

      <!-- 退货物流信息（已填写退货快递后置顶显示） -->
      <view v-if="order.returnExpressNo" class="logistics-section">
        <text class="section-title">退货物流</text>
        <view class="info-item">
          <text class="label">快递公司</text>
          <text class="value">{{ order.returnExpressCompany || '暂无' }}</text>
        </view>
        <view class="info-item">
          <text class="label">快递单号</text>
          <text class="value clickable" @click="copyReturnExpressNo">{{ order.returnExpressNo }}</text>
        </view>
        <view class="info-item" v-if="order.returnShipTime">
          <text class="label">寄出时间</text>
          <text class="value">{{ order.returnShipTime }}</text>
        </view>
      </view>

      <!-- 物流信息（已发货/待收货状态） -->
      <view v-if="showLogistics" class="logistics-section">
        <view class="section-header">
          <text class="section-title">物流信息</text>
          <button v-if="order.orderStatus === 2 && isSeller" class="logistics-edit-btn" @click="editLogistics">修改快递单号</button>
        </view>
        <view v-if="order.trackingNo" class="logistics-card" @click="viewLogistics">
          <view class="logistics-icon-wrap">
            <u-icon name="car" size="36" color="#ff6700"></u-icon>
          </view>
          <view class="logistics-info">
            <view class="logistics-row">
              <text class="logistics-label">快递公司</text>
              <text class="logistics-value">{{ order.logisticsCompany || '暂无' }}</text>
            </view>
            <view class="logistics-row">
              <text class="logistics-label">快递单号</text>
              <text class="logistics-value">{{ order.trackingNo }}</text>
            </view>
            <view class="logistics-row" v-if="logisticsStatusText">
              <text class="logistics-label">物流状态</text>
              <text class="logistics-value logistics-status" :class="{ 'status-abnormal': logisticsStatusText === '异常' }">{{ logisticsStatusText }}</text>
            </view>
          </view>
          <view class="logistics-arrow">
            <u-icon name="arrow-right" size="24" color="#999"></u-icon>
          </view>
        </view>
        <view v-else class="logistics-empty">
          <u-icon name="info-circle" size="28" color="#999"></u-icon>
          <text class="logistics-empty-text">物流信息待更新，请联系卖家</text>
        </view>
      </view>

      <!-- 自提信息 -->
      <view v-if="!isRefundStatus && isProductOrder && isPickupOrder" class="pickup-card">
        <view class="pickup-card-head">
          <text class="pickup-card-title">自提信息</text>
          <text v-if="order.pickupVerified" class="pickup-verified-tag">已核销</text>
          <text v-else class="pickup-pending-tag">待核销</text>
        </view>
        <view class="pickup-row">
          <text class="pickup-label">提货点</text>
          <text class="pickup-value">{{ order.pickupWarehouseName || order.pickupPointName || '—' }}</text>
        </view>
        <view class="pickup-row" v-if="order.pickupPointAddress">
          <text class="pickup-label">地址</text>
          <text class="pickup-value">{{ order.pickupPointAddress }}</text>
        </view>
        <view class="pickup-row" v-if="order.pickupPointPhone">
          <text class="pickup-label">电话</text>
          <text class="pickup-value">{{ order.pickupPointPhone }}</text>
        </view>
        <view class="pickup-row" v-if="order.pickupContactName || order.pickupContactPhone">
          <text class="pickup-label">取货人</text>
          <text class="pickup-value">{{ order.pickupContactName || '' }} {{ order.pickupContactPhone || '' }}</text>
        </view>
        <view class="pickup-code-box" v-if="order.pickupVerifyCode && !order.pickupVerified">
          <text class="pickup-code-label">{{ isSeller ? '请买家出示核销码' : '自提核销码' }}</text>
          <image
            v-if="pickupQrImagePath"
            class="pickup-qr-image"
            :src="pickupQrImagePath"
            mode="aspectFit"
            @longpress="savePickupQr"
          />
          <canvas
            canvas-id="orderPickupQrCanvas"
            class="pickup-qr-canvas-hidden"
            :style="{ width: '200px', height: '200px' }"
          />
          <text class="pickup-code-value">{{ order.pickupVerifyCode }}</text>
          <view class="pickup-code-actions">
            <text class="pickup-code-copy" @click="copyPickupCode">复制</text>
            <text class="pickup-code-copy" @click="savePickupQr">保存二维码</text>
          </view>
        </view>
        <view
          v-if="order.pickupLatitude && order.pickupLongitude"
          class="pickup-nav-link"
          @click="openPickupLocation"
        >打开地图导航</view>
      </view>

      <!-- 收货地址（快递订单显示，退款状态隐藏） -->
      <view v-if="!isRefundStatus && isProductOrder && !isPickupOrder" class="address-card">
        <view class="address-card-body">
          <view class="address-icon-wrap">
            <u-icon name="map-fill" size="36" color="#ff6700"></u-icon>
          </view>
          <view class="address-info">
            <view class="address-top">
              <text class="address-name">{{ receiverName }}</text>
              <text v-if="isSeller" class="address-phone">{{ receiverPhone }}</text>
            </view>
            <text class="address-text">{{ receiverAddress }}</text>
          </view>
          <view class="address-copy-btn" @click="copyAddress">
            <text class="address-copy-text">复制</text>
          </view>
        </view>
        <view v-if="order.identityRequired" class="identity-summary">
          <text class="identity-summary-label">清关实名</text>
          <text class="identity-summary-value">{{ order.buyerRealName || '—' }} {{ order.buyerIdCardMasked || '' }}</text>
        </view>
      </view>

      <!-- 退款信息（退款相关状态显示） -->
      <view v-if="isRefundStatus || isInterventionStatus" class="refund-info-section">
        <view class="section-header-with-btn">
          <text class="section-title">售后信息</text>
          <view class="section-link-btn" @click="isInterventionStatus ? goToInterventionDetail() : goToRefundDetail()">
            <text class="section-link-text">{{ isInterventionStatus ? '查看介入详情' : '查看售后详情' }}</text>
            <u-icon name="arrow-right" size="24" color="#ff6700"></u-icon>
          </view>
        </view>
        <!-- 卖家拒绝原因（卖家已拒绝状态显示） -->
        <view v-if="order.refundStatus === 6 && order.sellerResponse" class="refund-item reject-item">
          <text class="label">拒绝原因</text>
          <text class="value reject-reason">{{ order.sellerResponse }}</text>
        </view>
        <view class="refund-item">
          <text class="label">退款类型</text>
          <text class="value">{{ order.refundType === 2 ? '退货退款' : '仅退款' }}</text>
        </view>
        <view class="refund-item">
          <text class="label">退款原因</text>
          <text class="value">{{ order.refundReason || order.cancelReason || '与卖家协商一致' }}</text>
        </view>
        <view class="refund-item">
          <text class="label">退款金额</text>
          <text class="value highlight">¥{{ order.refundAmount || order.totalAmount }}</text>
        </view>
        <view v-if="order.refundTime" class="refund-item">
          <text class="label">申请时间</text>
          <text class="value">{{ order.refundTime }}</text>
        </view>
        <view v-if="order.refundDescription" class="refund-item">
          <text class="label">退款说明</text>
          <text class="value">{{ order.refundDescription }}</text>
        </view>
        <!-- 平台判决信息（已判决状态显示） -->
        <view v-if="interventionData && interventionData.status === 3" class="refund-item">
          <text class="label">判决结果</text>
          <text class="value highlight">{{ judgmentResultText }}</text>
        </view>
        <view v-if="interventionData && interventionData.status === 3 && interventionData.judgmentResult === 3 && interventionData.compensationAmount" class="refund-item">
          <text class="label">判决退款</text>
          <text class="value highlight">¥{{ Number(interventionData.compensationAmount).toFixed(2) }}</text>
        </view>
        <view v-if="interventionData && interventionData.result" class="refund-item">
          <text class="label">判决说明</text>
          <text class="value">{{ interventionData.result }}</text>
        </view>
      </view>

      <!-- 介入信息（平台介入相关状态显示） -->
      <!-- <view v-if="isInterventionStatus" class="intervention-info-section">
        <view class="section-header-with-btn">
          <text class="section-title">平台介入</text>
          <view class="section-link-btn" @click="goToInterventionDetail">
            <text class="section-link-text">查看介入详情</text>
            <u-icon name="arrow-right" size="24" color="#ff6700"></u-icon>
          </view>
        </view>
        <view class="intervention-status-row">
          <u-icon name="info-circle" size="32" color="#ff6700"></u-icon>
          <text class="intervention-status-text">{{ interventionStatusText }}</text>
        </view>
      </view> -->

      <!-- 商品信息 + 价格明细（合并为一个卡片） -->
      <view class="product-section">
        <!-- 会员/代理商订单：显示订单类型标签（不可跳转） -->
        <view v-if="!isProductOrder && order.orderType !== 9" class="shop-name-row">
          <view class="order-type-badge" :class="orderTypeBadgeClass">
            <u-icon :name="orderTypeIcon" size="28" color="#fff"></u-icon>
          </view>
          <text class="shop-name">{{ orderTypeLabel }}</text>
        </view>
        <!-- 卖家界面 商品订单：显示买家头像和昵称 -->
        <view v-if="isSeller" class="shop-name-row">
          <image
            v-if="order.buyerAvatar"
            class="seller-avatar"
            :src="order.buyerAvatar"
            mode="aspectFill"
            :lazy-load="false"
            :fade-show="false"
          ></image>
          <view v-else class="shop-avatar-icon">
			      <text class="avatar-text">{{ getAvatarText(order.buyerName) }}</text>
			    </view>
          <text class="shop-name">{{ order.buyerName }}</text>
          <u-icon name="arrow-right" size="24" color="#999"></u-icon>
        </view>
        <!-- 买家界面 商品订单：显示卖家头像和昵称 -->
        <view v-else class="shop-name-row" @click="goToShop">
          <image
            v-if="sellerInfo && sellerInfo.avatar"
            class="seller-avatar"
            :src="sellerInfo.avatar"
            mode="aspectFill"
            :lazy-load="false"
            :fade-show="false"
          ></image>
          <view v-else class="shop-avatar-icon seller-avatar">
			      <text class="avatar-text">{{ getAvatarText(sellerInfo ? sellerInfo.nickname : (order.sellerName || '商家')) }}</text>
			    </view>
          <text class="shop-name">{{ sellerInfo ? sellerInfo.nickname : (order.sellerName || '商家') }}</text>
          <u-icon name="arrow-right" size="24" color="#999"></u-icon>
        </view>
        <view v-for="(item, index) in orderItems" :key="item.id || item.productId || index" class="product-item" @click="isProductOrder && goToProduct(item)">
          <image :src="order.orderType === 9 ? '/static/qrcode.png' : parseProductImage(item.productImage)" class="product-image" mode="aspectFill" :lazy-load="false" :fade-show="false"></image>
          <view class="product-detail">
            <view class="product-row">
              <text class="product-name"><text v-if="isSeckillItem(item)" class="marketing-seckill-label">秒杀</text>{{ item.productName }}</text>
              <text class="product-price">¥{{ item.unitPrice }}</text>
            </view>
            <text class="product-spec">{{ item.productSpec || '默认规格' }}</text>
            <view class="product-count-row">
              <text class="product-count">x{{ item.quantity }}</text>
              <text v-if="isRefundStatus" class="refund-tag">{{ statusTitle }}</text>
            </view>
          </view>
        </view>
        <!-- 价格明细 -->
        <view class="price-summary">
          <view class="price-row">
            <text class="price-label">商品数量</text>
            <text class="price-val">{{ totalQuantity }}</text>
          </view>
          <view v-for="row in marketingPriceRows" :key="row.label" class="price-row">
            <text class="price-label">{{ row.label }}</text>
            <text class="price-val">¥{{ row.amount }}</text>
          </view>
          <view v-if="marketingDetailError" class="price-row" @click="loadMarketingDetail">
            <text class="price-label">{{ marketingDetailError }}，点击重试</text>
          </view>
          <view class="price-row">
            <text class="price-label">商品总金额</text>
            <text class="price-val">¥{{ itemsTotalPrice }}</text>
          </view>
          <view class="price-row" v-if="order.shippingFee !== undefined && order.shippingFee !== null">
            <text class="price-label">运费</text>
            <text class="price-val">{{ parseFloat(order.shippingFee) > 0 ? '¥' + order.shippingFee : '免运费' }}</text>
          </view>
          <view class="price-row total-row">
            <text class="price-label">订单金额</text>
            <text class="total-amount">¥{{ order.totalAmount }}</text>
          </view>
        </view>
      </view>

      <!-- 订单信息 -->
      <view class="order-info-section">
        <text class="section-title">订单信息</text>
        <view class="info-item">
          <text class="label">订单编号</text>
          <text class="value clickable" @click="copyOrderNo">{{ order.orderNo }}</text>
        </view>
        <view class="info-item">
          <text class="label">交易快照</text>
          <text class="value link" @click="viewSnapshot">发生交易争议时, 可作为判断依据 ></text>
        </view>
        <view v-if="order.transactionId" class="info-item">
          <text class="label">微信交易号</text>
          <text class="value clickable" @click="copyTransactionId">{{ order.transactionId }}</text>
        </view>
        <!-- 订单状态和卖家字段已隐藏
        <view class="info-item">
          <text class="label">订单状态</text>
          <text class="value">{{ statusTitle }}</text>
        </view>
        <view class="info-item">
          <text class="label">卖家</text>
          <text class="value">{{ order.sellerName || '商家' }}</text>
        </view>
        -->
        <view v-if="order.payMethod" class="info-item">
          <text class="label">支付方式</text>
          <text class="value">{{ payMethodText }}</text>
        </view>
        <view class="info-item">
          <text class="label">创建时间</text>
          <text class="value">{{ order.createTime }}</text>
        </view>
        <view v-if="order.payTime" class="info-item">
          <text class="label">付款时间</text>
          <text class="value">{{ order.payTime }}</text>
        </view>
        <view v-if="order.shipTime" class="info-item">
          <text class="label">发货时间</text>
          <text class="value">{{ order.shipTime }}</text>
        </view>
        <view v-if="order.receiveTime" class="info-item">
          <text class="label">收货时间</text>
          <text class="value">{{ order.receiveTime }}</text>
        </view>
        <view v-if="order.cancelTime" class="info-item">
          <text class="label">取消时间</text>
          <text class="value">{{ order.cancelTime }}</text>
        </view>
        <view v-if="order.cancelReason" class="info-item">
          <text class="label">取消原因</text>
          <text class="value">{{ order.cancelReason }}</text>
        </view>
        <view v-if="order.remark" class="info-item">
          <text class="label">买家备注</text>
          <text class="value">{{ order.remark }}</text>
        </view>
      </view>

      <!-- 卖家退货地址（退货退款状态） -->
      <view v-if="showReturnAddress && sellerReturnAddress" class="return-address-section">
        <text class="section-title">退货地址</text>
        <view class="address-content">
          <view class="address-name-row">
            <text class="address-name">{{ sellerReturnAddress.name }}</text>
            <text class="address-phone">{{ sellerReturnAddress.phone }}</text>
          </view>
          <view class="address-detail-row">
            <text class="address-text">{{ sellerReturnAddress.province || '' }} {{ sellerReturnAddress.city || '' }} {{ sellerReturnAddress.area || '' }} {{ sellerReturnAddress.address || '' }}</text>
          </view>
        </view>
        <view class="copy-address-bar" @click="copySellerAddress">
          <text class="copy-address-text">一键复制</text>
        </view>
      </view>

      <!-- 底部按钮区 -->
      <view class="footer-bar">
        <!-- 左侧：联系 + 分享 图标 -->
        <view class="footer-left">
          <view class="footer-icon-wrap" @click="contactSeller">
            <u-icon name="chat" size="36" color="#666"></u-icon>
            <text class="footer-icon-label">{{ isSeller ? '联系买家' : '联系卖家' }}</text>
          </view>
          <!-- #ifdef MP-WEIXIN -->
          <button v-if="showShareIcon" class="footer-icon-wrap share-btn-wrap" open-type="share">
            <u-icon name="share" size="36" color="#666"></u-icon>
            <text class="footer-icon-label">分享</text>
          </button>
          <!-- #endif -->
          <!-- #ifndef MP-WEIXIN -->
          <view v-if="showShareIcon" class="footer-icon-wrap" @tap.stop="handleShareOrder">
            <u-icon name="share" size="36" color="#666"></u-icon>
            <text class="footer-icon-label">分享</text>
          </view>
          <!-- #endif -->
        </view>

        <!-- 右侧：操作按钮 -->
        <view class="footer-btn-row">
          <!-- 待付款状态 - 买家 -->
          <template v-if="order.orderStatus === 0 && !isSeller">
            <button class="footer-btn ghost" @click="showMoreActions">更多</button>
            <button v-if="isProductOrder" class="footer-btn ghost" @click="reorder">再来一单</button>
            <button class="footer-btn primary" :disabled="isPaying" @click="handlePay">{{ isPaying ? '支付中...' : '立即支付' }}</button>
          </template>

          <!-- 待发货状态 - 买家：仅开放仅退款，不开放退货退款 -->
          <template v-if="order.orderStatus === 1 && !isSeller">
            <button class="footer-btn ghost" @click="applyRefund">申请退款</button>
          </template>
          <!-- 待发货状态 - 卖家 -->
          <template v-if="order.orderStatus === 1 && isSeller">
            <button class="footer-btn ghost" @click="sellerRefund">退款</button>
            <button v-if="isPickupOrder" class="footer-btn primary" @click="openVerifyPickup">核销自提</button>
            <button v-else class="footer-btn primary" @click="shipOrder">去发货</button>
          </template>

          <!-- 待收货状态 - 买家（自提订单隐藏快递收货按钮） -->
          <template v-if="order.orderStatus === 2 && !isSeller && !isPickupOrder">
            <button class="footer-btn ghost" @click="applyRefund">申请售后</button>
            <button class="footer-btn primary" @click="confirmReceive">确认收货</button>
          </template>
          <!-- 待收货状态 - 卖家 -->
          <template v-if="order.orderStatus === 2 && isSeller">
            <button class="footer-btn ghost" @click="sellerRefund">退款</button>
          </template>

          <!-- 已完成状态（自提完成仅保留再次购买，隐藏申请售后） -->
          <template v-if="order.orderStatus === 3 && !isSeller">
            <button v-if="!isPickupOrder" class="footer-btn ghost" @click="applyRefund">申请售后</button>
            <button v-if="isProductOrder" class="footer-btn primary" @click="buyAgain">再次购买</button>
          </template>

          <!-- 已取消状态 -->
          <template v-if="order.orderStatus === 4">
            <button class="footer-btn ghost" @click="deleteOrder">删除订单</button>
          </template>

          <!-- 退款申请中状态 (5) - 卖家未处理 -->
          <template v-if="order.orderStatus === 5 && order.refundStatus !== 6">
            <button v-if="!isSeller" class="footer-btn ghost" @click="cancelRefund">撤销售后</button>
            <button v-if="isSeller" class="footer-btn ghost" @click="rejectRefund">拒绝退款</button>
            <button v-if="isSeller" class="footer-btn primary" @click="approveRefund">同意退款</button>
          </template>

          <!-- 卖家已拒绝状态 (orderStatus=5, refundStatus=6) -->
          <template v-if="order.orderStatus === 5 && order.refundStatus === 6 && !isSeller">
            <button class="footer-btn ghost" @click="cancelRefund">撤销售后</button>
            <button class="footer-btn primary" @click="applyIntervention">申请介入</button>
          </template>

          <!-- 已退款状态 -->
          <template v-if="order.orderStatus === 7">
            <button class="footer-btn ghost" @click="deleteOrder">删除订单</button>
          </template>

          <!-- 退货中状态 (9) - 买家 -->
          <template v-if="order.orderStatus === 9 && !isSeller">
            <button class="footer-btn primary" @click="fillReturnLogistics">
              {{ order.returnExpressNo ? '修改物流单号' : '填写退货物流' }}
            </button>
          </template>

          <!-- 退货中状态 (9) - 卖家 -->
          <template v-if="order.orderStatus === 9 && isSeller && order.returnExpressNo">
            <button class="footer-btn ghost" @click="rejectReturnReceipt">拒绝收货</button>
            <button class="footer-btn primary" @click="confirmReturnReceipt">确认收货</button>
          </template>

          <!-- 退货申请中 (8) - 买家 -->
          <template v-if="order.orderStatus === 8 && !isSeller">
            <button class="footer-btn primary" @click="fillReturnLogistics">填写退货物流</button>
          </template>

          <!-- 部分退款状态 (17) - 买家 -->
          <template v-if="order.orderStatus === 17 && !isSeller">
            <button class="footer-btn ghost" @click="goToRefundDetail">售后详情</button>
            <button class="footer-btn ghost" @click="applyRefund">申请退款</button>
          </template>
          <!-- 部分退款状态 (17) - 卖家 -->
          <template v-if="order.orderStatus === 17 && isSeller">
            <button class="footer-btn ghost" @click="goToRefundDetail">售后详情</button>
            <button class="footer-btn ghost" @click="sellerRefund">退款</button>
          </template>
        </view>
      </view>
    </view>

    <!-- 商户未开通收款弹窗 -->
    <view v-if="showMerchantTipModal" class="merchant-tip-mask" @click.self="showMerchantTipModal = false">
      <view class="merchant-tip-modal">
        <view class="merchant-tip-title">提醒Ta开通在线收款</view>
        <view class="merchant-tip-content">Ta还未开通在线收款，开通后可以直接付款给Ta</view>
        <view class="merchant-tip-btns">
          <view class="merchant-tip-btn cancel-btn" @click="showMerchantTipModal = false">取消</view>
          <!-- #ifdef MP-WEIXIN -->
          <button class="merchant-tip-btn confirm-btn share-btn" open-type="share">提醒Ta开通</button>
          <!-- #endif -->
          <!-- #ifndef MP-WEIXIN -->
          <view class="merchant-tip-btn confirm-btn share-btn" @tap.stop="handleShareOrder">提醒Ta开通</view>
          <!-- #endif -->
        </view>
      </view>
    </view>

    <!-- 离屏Canvas用于生成分享图片 -->
    <canvas canvas-id="shareCanvas" style="position: fixed; left: -9999px; top: -9999px; width: 500px; height: 400px; pointer-events: none;"></canvas>

    <!-- 联系方式弹窗 -->
    <u-action-sheet @click="clickContactActionSheet" safe-area-inset-bottom :list="contactActionOptions" v-model="showContactAction"></u-action-sheet>
    <u-popup v-model="showContactInfo" mode="bottom" border-radius="32">
      <view class="contact-sheet">
        <view class="contact-qrcode" v-if="contactQrCodeUrl">
          <image class="contact-qrcode-img" :src="contactQrCodeUrl" mode="aspectFit" show-menu-by-longpress></image>
          <view class="contact-qrcode-tip">长按识别二维码</view>
        </view>
        <view class="contact-row" v-if="contactProfile && contactProfile.wxNumber">
          <view class="contact-label">微信号</view>
          <view class="contact-value">{{ contactProfile.wxNumber }}</view>
          <view class="contact-action" @tap="contactCopyText(contactProfile.wxNumber)">复制</view>
        </view>
        <view class="contact-row" v-if="contactProfile && contactProfile.qqNumber">
          <view class="contact-label">QQ号</view>
          <view class="contact-value">{{ contactProfile.qqNumber }}</view>
          <view class="contact-action" @tap="contactCopyText(contactProfile.qqNumber)">复制</view>
        </view>
        <view class="contact-row" v-if="contactProfile && contactProfile.phone">
          <view class="contact-label">手机号</view>
          <view class="contact-value">{{ contactProfile.phone }}</view>
          <view class="contact-action" @tap="contactCopyText(contactProfile.phone)">复制</view>
          <view class="contact-action primary" @tap="contactCallPhone(contactProfile.phone)">打电话</view>
        </view>
        <view class="contact-row" v-if="contactProfileLoading">
          <view class="contact-loading">加载中...</view>
        </view>
        <view class="contact-row" v-if="!contactProfileLoading && !contactQrCodeUrl && !(contactProfile && (contactProfile.wxNumber || contactProfile.phone || contactProfile.qqNumber))">
          <view class="contact-loading">暂无可展示的联系信息</view>
        </view>
        <view class="contact-cancel" @tap="showContactInfo=false">取消</view>
        <view class="safe-area-inset-bottom"></view>
      </view>
    </u-popup>

    <!-- 卖家同意退款弹窗（支持调整金额） -->
    <u-popup v-model="showAgreeDialog" mode="center" :round="16" :closeable="true" @close="showAgreeDialog=false">
      <view class="agree-dialog">
        <view class="agree-dialog-title">同意退款</view>
        <view class="agree-amount-area">
          <text class="agree-amount-prefix">¥</text>
          <input class="agree-amount-input" type="digit" v-model="agreeRefundAmount" :placeholder="$formatPrice(order.refundAmount || order.totalAmount, { showSymbol: false })" />
        </view>
        <view class="agree-origin">买家申请 {{ $formatPrice(order.refundAmount || order.totalAmount) }}，可修改实际退款金额</view>
        <view v-if="agreeRefundAmount && Number(agreeRefundAmount) < Number(order.refundAmount || order.totalAmount)" class="agree-tip">将进行部分退款</view>
        <view class="agree-dialog-btns">
          <button class="agree-btn cancel" @click="showAgreeDialog=false">取消</button>
          <button class="agree-btn confirm" @click="confirmAgreeRefund">确认</button>
        </view>
      </view>
    </u-popup>

    <!-- 非订单本人：无权限弹窗 -->
    <u-popup v-model="showNoPermission" mode="center" :round="16" :mask-close-able="false" :closeable="false">
      <view class="no-permission-dialog">
        <view class="no-permission-title">你无权限</view>
        <view class="no-permission-desc">仅购买人可查看此订单</view>
        <button class="no-permission-btn" @click="onPermissionKnown">知道了</button>
      </view>
    </u-popup>

  </view>
</template>

<script>
import { imageUtil } from '@/utils/imageUtil.js';
import { queryLogistics } from '@/api/logistics.js';
import shareMixin from '@/mixins/shareMixin.js';
import contactMixin from '@/mixins/contactMixin.js';
import { getCurrentUserId } from '@/utils/contact.js'
import { launchAppMiniProgramPay, launchH5MiniProgramPay } from '@/utils/paymentBridge.js'
import { shareMiniProgramToWeChatFriend } from '@/utils/shareUtil.js';
import { orderMarketingRows, isSeckillOrderItem } from '@/utils/marketingOrderDetail';
import { confirmPayThenRedirect } from '@/utils/waitPaymentConfirm.js';
import { drawVerifyQrcode, saveImageToAlbum } from '@/utils/verifyQrcode.js';

export default {
  mixins: [shareMixin, contactMixin],
  data() {
    return {
      orderNo: '',
      order: {},
      marketingDetail: null,
      marketingDetailError: '',
      loading: true,
      countdownText: '',
      countdownTimer: null,
      refundCountdownText: '23时59分',
      refundHandleCountdown: '',
      refundHandleTimer: null,
      isPaying: false,
      logisticsStatusText: '', // 物流最新状态文字
      interventionData: null,  // 介入记录数据
      sellerInfo: null,        // 卖家用户信息
      showMerchantTipModal: false, // 商户未开通收款弹窗
      shareImagePath: '',      // 分享图片路径
      showAgreeDialog: false,  // 同意退款弹窗
      agreeRefundAmount: '',   // 实际退款金额
      returnConfirmCountdown: '',  // 退货确认收货倒计时文本
      returnConfirmTimer: null,     // 退货确认收货定时器
      miniProgramPayReturnHandler: null,
      lastHandledMiniProgramPaySignature: '',
      verifyCodeInput: '',
      showNoPermission: false,
      pickupQrImagePath: ''
    };
  },
  computed: {
    marketingPriceRows() { return orderMarketingRows(this.marketingDetail); },
    isPickupOrder() {
      return this.order && this.order.deliveryType === 'pickup';
    },
    isSeller() {
      const currentUserId = getCurrentUserId();
      if (!currentUserId) return false;
      const isBuyer = this.order.userId && String(currentUserId) === String(this.order.userId);
      const isSellerById = this.order.sellerId && String(currentUserId) === String(this.order.sellerId);
      // 买家和卖家是同一人时，根据客户端当前模式判断
      if (isBuyer && isSellerById) {
        return this.$store.state.isSeller;
      }
      return isSellerById;
    },
    orderItems() {
      return this.order.items || [];
    },
    // 支付方式文本
    payMethodText() {
      const methodMap = {
        'WECHAT_MP': '微信支付',
        'ALIPAY_MP': '支付宝',
        'BALANCE': '余额支付',
        'WECHAT_APP': '微信支付',
        'ALIPAY_APP': '支付宝',
        'WECHAT_H5': '微信支付',
        'ALIPAY_H5': '支付宝'
      };
      return methodMap[this.order.payMethod] || this.order.payMethod || '';
    },
    // 状态样式类
    statusClass() {
      const statusMap = {
        0: 'pending-payment',   // 待付款
        1: 'pending-shipment',  // 待发货
        2: 'pending-receipt',   // 待收货
        3: 'completed',         // 已完成
        4: 'cancelled',         // 已取消
        5: 'refund-requested',  // 退款申请中
        6: 'refunding',         // 退款中
        7: 'refunded',          // 已退款
        8: 'return-requested',  // 退货申请中
        9: 'returning',         // 退货中
        10: 'return-refunding', // 退货退款中
        11: 'return-completed',  // 退货完成
        12: 'intervention',      // 平台介入中
        13: 'intervention',      // 平台判决中
        14: 'intervention',       // 平台判决完成
        17: 'partial-refunded'    // 部分退款
      };
      return statusMap[this.order.orderStatus] || '';
    },
    // 状态标题
    statusTitle() {
      const code = Number(this.order.orderStatus);
      const rs = Number(this.order.refundStatus);
      // 如果是退款申请中状态，检查退款单状态
      if (code === 5 && rs === 6) {
        return '卖家已拒绝';
      }
      if (code === 6 || rs === 2) {
        return '退款中';
      }
      // 介入状态下，用介入记录的真实状态修正显示
      if ([12, 13].includes(code) && this.interventionData) {
        if (this.interventionData.status === 3) return '平台判决完成';
        if (this.interventionData.status === 4) return '介入已关闭';
      }
      // 状态9: 根据退货物流单号区分"退货中(待寄出)"和"买家已退货"
      if (code === 9) {
        return this.order.returnExpressNo ? '买家已退货' : '退货中(待寄出)';
      }
      // 自提订单：待发货展示为待自提
      if (code === 1 && this.isPickupOrder) {
        return this.order.pickupVerified ? '已自提' : '待自提';
      }
      if (code === 2 && this.isPickupOrder) {
        return '待自提';
      }
      if (code === 3 && this.isPickupOrder && this.order.pickupVerified) {
        return '自提完成';
      }
      const statusMap = {
        0: '待付款',
        1: '待发货',
        2: '待收货',
        3: '已完成',
        4: '已取消',
        5: '退款申请中',
        6: '退款中',
        7: '已退款',
        8: '退货申请中',
        9: '退货中',
        10: '退货退款中',
        11: '退货完成',
        12: '平台介入中',
        13: '平台判决中',
        14: '平台判决完成',
        15: '交易关闭',
        16: '超时取消',
        17: '部分退款'
      };
      return statusMap[code] || '未知状态';
    },
    // 状态描述
    statusDesc() {
      // 如果是卖家拒绝状态，显示拒绝原因
      if (this.order.orderStatus === 5 && this.order.refundStatus === 6) {
        return this.order.sellerResponse || '卖家拒绝了您的退款申请，您可以修改申请或申请平台介入';
      }
      // 介入状态下，用介入记录的真实状态修正描述
      if ([12, 13].includes(this.order.orderStatus) && this.interventionData) {
        if (this.interventionData.status === 3) return '平台已做出判决，请查看介入详情';
        if (this.interventionData.status === 4) return '介入已关闭';
      }
      if (this.order.orderStatus === 1 && this.isPickupOrder) {
        return this.isSeller ? '请核销买家出示的自提码' : '请前往提货点出示核销码取货';
      }
      const descMap = {
        0: '请尽快完成付款',
        1: '等待卖家发货',
        2: '卖家已发货，请注意查收',
        3: '交易已完成',
        4: '订单已取消',
        5: '等待卖家处理退款申请',
        6: '卖家已同意，退款处理中',
        7: '退款已完成',
        8: '等待卖家处理退货申请',
        9: this.order.returnExpressNo ? '退货物流已提交，等待卖家确认收货' : '请尽快寄回商品并填写物流信息',
        10: '卖家确认收货后将完成退款',
        11: '退货退款已完成',
        12: '平台已介入处理此纠纷',
        13: '平台正在进行判决',
        14: '平台判决已完成',
        17: '已完成部分退款¥' + (this.order.refundAmount || 0) + '，您可继续申请售后'
      };
      return descMap[this.order.orderStatus] || '';
    },
    // 是否是商品订单（orderType=1 或未设置）
    isProductOrder() {
      const t = this.order.orderType;
      return !t || t == 1;
    },
    // 订单类型标签文字
    orderTypeLabel() {
      const map = {
        2: '会员订单',
        3: '代理商订单',
        4: '会员卡密订单',
        5: '代理商卡密订单',
        6: '卡密赠送订单'
      };
      return map[this.order.orderType] || '订单';
    },
    // 订单类型图标
    orderTypeIcon() {
      const map = {
        2: 'gift',
        3: 'star',
        4: 'gift',
        5: 'star',
        6: 'gift'
      };
      return map[this.order.orderType] || 'info-circle';
    },
    // 订单类型徽章样式
    orderTypeBadgeClass() {
      const map = {
        2: 'badge-member',
        3: 'badge-agent',
        4: 'badge-member',
        5: 'badge-agent',
        6: 'badge-member'
      };
      return map[this.order.orderType] || 'badge-member';
    },
    // 是否是退款相关状态（含平台介入，避免退款中/介入中信息不显示）
    isRefundStatus() {
      return [5, 6, 7, 8, 9, 10, 11, 12, 13, 14].includes(this.order.orderStatus)
        || this.order.refundStatus === 2
        || this.order.refundStatus === 6
        || this.order.refundStatus === 7;
    },
    // 是否是平台介入相关状态（orderStatus 12/13/14 或者有介入记录）
    isInterventionStatus() {
      return [12, 13, 14].includes(this.order.orderStatus)
        || this.order.refundStatus === 7
        || this.interventionData !== null;
    },
    // 介入状态文本（优先使用介入记录的状态）
    interventionStatusText() {
      if (this.interventionData) {
        const statusMap = {
          0: '平台已收到申请，等待受理',
          1: '平台正在调查处理中',
          2: '平台正在进行判决',
          3: '平台已做出判决',
          4: '介入已关闭'
        };
        return statusMap[this.interventionData.status] || '平台介入中';
      }
      const orderStatusMap = {
        12: '平台已介入，正在处理中',
        13: '平台正在进行判决',
        14: '平台判决已完成'
      };
      return orderStatusMap[this.order.orderStatus] || '平台介入中';
    },
    // 判决结果文本
    judgmentResultText() {
      if (!this.interventionData || !this.interventionData.judgmentResult) return '';
      const resultMap = {
        1: '支持买家(仅退款)',
        2: '支持卖家',
        3: '部分退款',
        4: '支持买家(退货退款)'
      };
      return resultMap[this.interventionData.judgmentResult] || '已判决';
    },
    // 是否显示物流信息（自提订单不展示快递物流）
    showLogistics() {
      return this.isProductOrder && !this.isPickupOrder && [2, 3].includes(this.order.orderStatus);
    },
    // 是否显示退货地址（退货退款类型，卖家同意退货后才显示）
    showReturnAddress() {
      return this.order.refundType === 2 && [8, 9, 10, 11].includes(this.order.orderStatus);
    },
    // 解析收货人信息
    receiverName() {
      return this.parseReceiverInfo('name');
    },
    receiverPhone() {
      return this.parseReceiverInfo('phone');
    },
    receiverAddress() {
      return this.parseReceiverInfo('address');
    },
    // 解析卖家退货地址
    sellerReturnAddress() {
      if (!this.order.sellerReturnAddress) return null;
      try {
        return typeof this.order.sellerReturnAddress === 'string'
          ? JSON.parse(this.order.sellerReturnAddress)
          : this.order.sellerReturnAddress;
      } catch (e) {
        return null;
      }
    },
    // 自动确认收货倒计时文本（发货后 autoConfirmDays 天）
    autoConfirmText() {
      if (this.order.orderStatus !== 2 || !this.order.shipTime) return '';
      const confirmDays = this.order.autoConfirmDays || 10;
      const shipTime = new Date(this.order.shipTime.replace(/-/g, '/'));
      const deadline = new Date(shipTime.getTime() + confirmDays * 24 * 60 * 60 * 1000);
      const now = new Date();
      const diff = deadline - now;
      if (diff <= 0) return '';
      const remainDays = Math.floor(diff / (24 * 60 * 60 * 1000));
      const hours = Math.floor((diff % (24 * 60 * 60 * 1000)) / (60 * 60 * 1000));
      return `${remainDays}天${hours}小时`;
    },
    // 是否显示左侧分享图标（普通订单状态显示，退款/取消等状态不显示）
    showShareIcon() {
      return [0, 1, 2, 3].includes(this.order.orderStatus);
    },
    // 商品总数量
    totalQuantity() {
      return this.orderItems.reduce((sum, item) => sum + (item.quantity || 0), 0);
    },
    // 商品总金额（不含运费）
    itemsTotalPrice() {
      const total = this.orderItems.reduce((sum, item) => {
        const amount = this.marketingDetail && item.totalAmount !== undefined && item.totalAmount !== null
          ? Number(item.totalAmount)
          : (parseFloat(item.unitPrice) || 0) * (item.quantity || 0);
        return sum + amount;
      }, 0);
      return total.toFixed(2);
    }
  },
  onLoad(options) {
    if (options.orderNo) {
      this.orderNo = options.orderNo;
    } else {
      uni.showToast({ title: '订单号不存在', icon: 'none' });
      setTimeout(() => uni.navigateBack(), 1500);
    }
    this.miniProgramPayReturnHandler = (payload = {}) => {
      this.handleMiniProgramPayReturn(payload);
    };
    uni.$on('MINI_PROGRAM_PAY_RETURN', this.miniProgramPayReturnHandler);
    // 监听发货成功事件
    uni.$on('orderShipped', this.onOrderShipped);
  },
  onShow() {
    // 每次页面显示时自动刷新订单详情（从子页面返回后也会触发）
    if (this.orderNo) {
      this.loadOrderDetail();
    }
    this.consumeMiniProgramPayReturn();
  },
  beforeDestroy() {
    if (this.countdownTimer) {
      clearInterval(this.countdownTimer);
    }
    if (this.refundHandleTimer) {
      clearInterval(this.refundHandleTimer);
    }
    if (this.returnConfirmTimer) {
      clearInterval(this.returnConfirmTimer);
    }
    // 移除事件监听
    uni.$off('orderShipped', this.onOrderShipped);
    if (this.miniProgramPayReturnHandler) {
      uni.$off('MINI_PROGRAM_PAY_RETURN', this.miniProgramPayReturnHandler);
      this.miniProgramPayReturnHandler = null;
    }
  },
  methods: {
    consumeMiniProgramPayReturn() {
      const payload = uni.getStorageSync('__mini_program_pay_return__');
      if (payload) {
        this.handleMiniProgramPayReturn(payload);
      }
    },
    handleMiniProgramPayReturn(payload = {}) {
      if (!payload) {
        return false;
      }
      if (payload.payResult === 'cancel') {
        const signature = [
          payload.payResult || '',
          payload.bizType || '',
          payload.orderNo || '',
          payload.bridgeNo || ''
        ].join('|');
        if (signature && signature === this.lastHandledMiniProgramPaySignature) {
          return false;
        }
        this.lastHandledMiniProgramPaySignature = signature;
        uni.removeStorageSync('__mini_program_pay_return__');
        try { uni.hideLoading(); } catch (e) {}
        uni.showToast({
          title: '你已取消支付',
          icon: 'none'
        });
        return true;
      }
      if (payload.payResult !== 'success') {
        return false;
      }
      if (payload.bizType === 'virtual_membership') {
        return false;
      }
      if (payload.orderNo && String(payload.orderNo) !== String(this.orderNo)) {
        return false;
      }

      const signature = [
        payload.payResult || '',
        payload.bizType || '',
        payload.orderNo || '',
        payload.bridgeNo || ''
      ].join('|');
      if (signature && signature === this.lastHandledMiniProgramPaySignature) {
        return false;
      }
      this.lastHandledMiniProgramPaySignature = signature;

      uni.removeStorageSync('__mini_program_pay_return__');
      try { uni.hideLoading(); } catch (e) {}
      uni.$emit('refreshOrderList');
      const targetOrderNo = payload.orderNo || this.order.orderNo;
      const targetAmount = payload.payAmount || (this.order ? this.order.totalAmount : 0);
      if (targetOrderNo) {
        confirmPayThenRedirect(this, {
          orderNo: targetOrderNo,
          totalAmount: targetAmount
        });
      }
      return true;
    },
    // 发货成功回调，刷新订单详情
    onOrderShipped(data) {
      if (data.orderNo === this.orderNo) {
        this.loadOrderDetail();
      }
    },

    isSeckillItem(item) { return isSeckillOrderItem(this.marketingDetail,item); },
    async loadMarketingDetail() {
      this.marketingDetail=null;
      this.marketingDetailError='';
      try {
        const res=await this.$get('/marketing/order/'+encodeURIComponent(this.orderNo),{}, {showLoading:false,showError:false});
        this.marketingDetail=res.data || null;
      } catch (e) {
        this.marketingDetailError='优惠明细加载失败';
      }
    },
    // 加载订单详情
    async loadOrderDetail() {
      try {
        this.loading = true;
        const res = await this.$get('/order/detail', { orderNo: this.orderNo });

        if (res.code === 200 && res.data) {
          this.order = res.data;
          await this.loadMarketingDetail();
          this.generatePickupQr();
          // 兼容微信交易号字段名
          if (!this.order.transactionId && this.order.payOrderNo) {
            this.order.transactionId = this.order.payOrderNo;
          }
          console.log('【订单详情】加载成功:', this.order);

          // 设置导航栏标题
          uni.setNavigationBarTitle({
            title: '订单详情'
          });

          // 待付款状态启动倒计时
          if (this.order.orderStatus === 0) {
            this.startPaymentCountdown();
          }

          // 售后申请中状态(5/8)启动倒计时
          if ([5, 8].includes(this.order.orderStatus) && this.order.refundStatus !== 6) {
            this.startRefundHandleCountdown();
          }

          // 退货中且已提交退货单号：启动卖家确认收货倒计时
          if (this.order.orderStatus === 9 && this.order.returnExpressNo) {
            this.startReturnConfirmCountdown();
          }

          // 退货退款类型：如果/order/detail未返回卖家地址，通过专用接口补充获取
          if (this.order.refundType === 2 && !this.order.sellerReturnAddress && this.order.refundNo) {
            this.loadSellerReturnAddress(this.order.refundNo);
          }

          // 待收货/已完成状态：获取物流最新状态（仅商品订单）
          if (this.isProductOrder && [2, 3].includes(this.order.orderStatus)) {
            this.loadLogisticsStatus();
          }

          // 查询是否有介入记录
          this.loadInterventionInfo();

          // 查询卖家用户信息（仅商品订单且有有效卖家ID）
          if ((this.isProductOrder || this.order.orderType === 9) && this.order.sellerId && this.order.sellerId > 0) {
            this.loadSellerInfo(this.order.sellerId);
          }

          // 处理买家信息
          this.order.buyerName = this.order.userName || '未知用户'
          
          if (this.order.userAvatar) {
            this.order.buyerAvatar = imageUtil.getImageUrl(this.order.userAvatar) || 'https://qaw.wwyxc.xyz/api/files/images/public/default_logo.png'
          }

        } else {
          throw new Error(res.message || '加载订单失败');
        }
      } catch (error) {
        console.error('【订单详情】加载失败:', error);
        const msg = (error && (error.message || error.errMsg || error.msg)) || '';
        const denied = /无权限|403|forbidden/i.test(String(msg))
          || (error && (error.statusCode === 403 || error.code === 403));
        if (denied) {
          this.showNoPermission = true;
          this.order = {};
        } else {
          uni.showToast({ title: msg || '加载失败', icon: 'none' });
        }
      } finally {
        this.loading = false;
      }
    },
    onPermissionKnown() {
      this.showNoPermission = false;
      uni.navigateBack({
        fail: () => {
          uni.switchTab({ url: '/pages/index/index' });
        }
      });
    },

    // 获取头像文字
    getAvatarText(name) {
      if (!name) return '商';
      return String(name).substring(0, 1);
    },

    // 通过专用接口加载卖家退货地址
    async loadSellerReturnAddress(refundNo) {
      try {
        const res = await this.$get(`/order/return/address/${refundNo}`);
        if (res.code === 200 && res.data) {
          // 将地址设置到order对象上，触发computed属性更新
          this.$set(this.order, 'sellerReturnAddress', JSON.stringify(res.data));
        }
      } catch (e) {
        console.warn('通过专用接口获取卖家退货地址失败:', e);
      }
    },

    // 获取物流最新状态
    async loadLogisticsStatus() {
      try {
        const res = await queryLogistics(this.orderNo);
        if (res.code === 200 && res.data) {
          const statusMap = {
            0: '待揽收',
            1: '已揽件',
            2: '运输中',
            3: '派件中',
            4: '已签收',
            5: '异常',
            6: '代签收'
          };
          this.logisticsStatusText = statusMap[res.data.status] || '';
        }
      } catch (e) {
        console.warn('获取物流状态失败:', e);
      } finally {
        // queryLogistics 走 uni.request 会被全局拦截器显示 showLoading，需手动关闭
        try { uni.hideLoading(); } catch (e) {}
      }
    },

    // 解析收货人信息
    parseReceiverInfo(field) {
      if (!this.order.receiverInfo) return '';
      try {
        const receiver = typeof this.order.receiverInfo === 'string'
          ? JSON.parse(this.order.receiverInfo)
          : this.order.receiverInfo;
        if (field === 'name') return receiver.name || receiver.consignee || '';
        if (field === 'phone') return receiver.phone || receiver.tel || '';
        if (field === 'address') {
          return (receiver.province || '') + (receiver.city || '') +
                 (receiver.district || '') + (receiver.detail || receiver.address || '');
        }
      } catch (e) {
        if (field === 'address') return this.order.receiverInfo;
      }
      return '';
    },

    // 解析商品图片
    parseProductImage(imageStr) {
      if (!imageStr || imageStr === '[]' || imageStr === 'null') {
        return '/static/logo.jpg';
      }
      try {
        if (imageStr.startsWith('[')) {
          const images = JSON.parse(imageStr);
          if (Array.isArray(images) && images.length > 0) {
            return imageUtil.getImageUrl(images[0]) || '/static/logo.jpg';
          }
        }
        return imageUtil.getImageUrl(imageStr) || '/static/logo.jpg';
      } catch (e) {
        return imageUtil.getImageUrl(imageStr) || '/static/logo.jpg';
      }
    },

    // 启动付款倒计时
    startPaymentCountdown() {
      // 先清除已有的定时器，防止重复叠加
      if (this.countdownTimer) {
        clearInterval(this.countdownTimer);
        this.countdownTimer = null;
      }

      // 基于订单创建时间计算剩余秒数（超时时间30分钟）
      const TIMEOUT_MS = 30 * 60 * 1000;
      let totalSeconds;

      if (this.order.createTime) {
        const createTime = new Date(this.order.createTime.replace(/-/g, '/'));
        const expireTime = createTime.getTime() + TIMEOUT_MS;
        totalSeconds = Math.floor((expireTime - Date.now()) / 1000);
        if (totalSeconds <= 0) {
          // 已超时，仅清空文本，不再调loadOrderDetail避免死循环
          this.countdownText = '';
          return;
        }
      } else {
        // 兜底：如果没有 createTime，使用默认30分钟
        totalSeconds = 30 * 60;
      }

      const updateCountdown = () => {
        if (totalSeconds <= 0) {
          this.countdownText = '';
          clearInterval(this.countdownTimer);
          this.countdownTimer = null;
          // 倒计时结束，刷新一次订单状态
          this.loadOrderDetail();
          return;
        }

        const minutes = Math.floor(totalSeconds / 60);
        const seconds = totalSeconds % 60;
        this.countdownText = `${minutes}分${seconds}秒`;
        totalSeconds--;
      };

      updateCountdown();
      this.countdownTimer = setInterval(updateCountdown, 1000);
    },

    // 启动售后处理倒计时（基于 refundAutoApproveHours）
    startRefundHandleCountdown() {
      if (this.refundHandleTimer) {
        clearInterval(this.refundHandleTimer);
        this.refundHandleTimer = null;
      }

      const hours = this.order.refundAutoApproveHours || 48;
      const TIMEOUT_MS = hours * 60 * 60 * 1000;
      let totalSeconds;

      // 优先使用退款申请时间，否则兜底
      const applyTimeStr = this.order.refundApplyTime;
      if (applyTimeStr) {
        const applyTime = new Date(applyTimeStr.replace(/-/g, '/')).getTime();
        const deadline = applyTime + TIMEOUT_MS;
        totalSeconds = Math.max(0, Math.floor((deadline - Date.now()) / 1000));
      } else {
        totalSeconds = hours * 60 * 60;
      }

      if (totalSeconds <= 0) {
        this.refundHandleCountdown = '';
        return;
      }

      const formatTime = (secs) => {
        const h = Math.floor(secs / 3600);
        const m = Math.floor((secs % 3600) / 60);
        const s = secs % 60;
        if (h > 0) {
          return `${h}时${m}分${s}秒`;
        }
        return `${m}分${s}秒`;
      };

      this.refundHandleCountdown = formatTime(totalSeconds);
      this.refundHandleTimer = setInterval(() => {
        totalSeconds--;
        if (totalSeconds <= 0) {
          this.refundHandleCountdown = '';
          clearInterval(this.refundHandleTimer);
          this.refundHandleTimer = null;
          this.loadOrderDetail();
          return;
        }
        this.refundHandleCountdown = formatTime(totalSeconds);
      }, 1000);
    },

    // 启动退货确认收货倒计时（基于 returnShipTime + autoConfirmDays）
    startReturnConfirmCountdown() {
      if (this.returnConfirmTimer) {
        clearInterval(this.returnConfirmTimer);
        this.returnConfirmTimer = null;
      }

      const days = this.order.autoConfirmDays || 10;
      const TIMEOUT_MS = days * 24 * 60 * 60 * 1000;
      let totalSeconds;

      const shipTimeStr = this.order.returnShipTime;
      if (shipTimeStr) {
        const shipTime = new Date(shipTimeStr.replace(/-/g, '/')).getTime();
        const deadline = shipTime + TIMEOUT_MS;
        totalSeconds = Math.max(0, Math.floor((deadline - Date.now()) / 1000));
      } else {
        totalSeconds = days * 24 * 60 * 60;
      }

      if (totalSeconds <= 0) {
        this.returnConfirmCountdown = '';
        return;
      }

      const formatTime = (secs) => {
        const d = Math.floor(secs / 86400);
        const h = Math.floor((secs % 86400) / 3600);
        const m = Math.floor((secs % 3600) / 60);
        const s = secs % 60;
        if (d > 0) return `${d}天${h}时${m}分${s}秒`;
        if (h > 0) return `${h}时${m}分${s}秒`;
        return `${m}分${s}秒`;
      };

      this.returnConfirmCountdown = formatTime(totalSeconds);
      this.returnConfirmTimer = setInterval(() => {
        totalSeconds--;
        if (totalSeconds <= 0) {
          this.returnConfirmCountdown = '';
          clearInterval(this.returnConfirmTimer);
          this.returnConfirmTimer = null;
          this.loadOrderDetail();
          return;
        }
        this.returnConfirmCountdown = formatTime(totalSeconds);
      }, 1000);
    },

    // 复制订单号
    copyOrderNo() {
      uni.setClipboardData({
        data: this.order.orderNo,
        success: () => uni.showToast({ title: '复制成功', icon: 'success' })
      });
    },

    // 复制收货地址
    copyAddress() {
      const text = `${this.receiverName} ${this.receiverPhone} ${this.receiverAddress}`;
      uni.setClipboardData({
        data: text,
        success: () => uni.showToast({ title: '复制成功', icon: 'success' })
      });
    },

    // 格式化微信交易号（截断显示）
    formatTransactionId(id) {
      if (!id || id.length <= 12) return id;
      return id.substring(0, 6) + '...' + id.substring(id.length - 6);
    },

    // 复制微信交易号
    copyTransactionId() {
      uni.setClipboardData({
        data: this.order.transactionId,
        success: () => uni.showToast({ title: '复制成功', icon: 'success' })
      });
    },

    // 查看交易快照
    viewSnapshot() {
      uni.navigateTo({
        url: '/subpages/order/others/transactionSnapshot?orderNo=' + this.order.orderNo
      });
    },

    // 复制运单号
    copyTrackingNo() {
      uni.setClipboardData({
        data: this.order.trackingNo,
        success: () => uni.showToast({ title: '复制成功', icon: 'success' })
      });
    },

    // 复制退货快递单号
    copyReturnExpressNo() {
      if (!this.order.returnExpressNo) return;
      uni.setClipboardData({
        data: this.order.returnExpressNo,
        success: () => uni.showToast({ title: '复制成功', icon: 'success' })
      });
    },

    // 一键复制卖家退货地址
    copySellerAddress() {
      if (!this.sellerReturnAddress) return;
      const addr = this.sellerReturnAddress;
      const text = `${addr.name} ${addr.phone}\n${addr.province || ''}${addr.city || ''}${addr.area || ''}${addr.address || ''}`;
      uni.setClipboardData({
        data: text,
        success: () => uni.showToast({ title: '地址已复制', icon: 'success' })
      });
    },

    // 联系卖家/买家
    contactSeller() {
      const targetUserId = this.isSeller ? this.order.userId : this.order.sellerId;
      this.openContactOptions(targetUserId);
    },

    // 更多操作（收纳次要按钮）
    showMoreActions() {
      const actions = [];
      // 待付款状态：收纳取消订单
      if (this.order.orderStatus === 0 && !this.isSeller) {
        actions.push('取消订单');
      }
      if (actions.length === 0) return;
      uni.showActionSheet({
        itemList: actions,
        success: (res) => {
          switch (actions[res.tapIndex]) {
            case '取消订单':
              this.cancelOrder();
              break;
          }
        }
      });
    },

    // 取消订单
    async cancelOrder() {
      uni.showModal({
        title: '取消订单',
        content: '确定要取消此订单吗？',
        success: async (res) => {
          if (res.confirm) {
            try {
              uni.showLoading({ title: '处理中...' });
              const result = await this.$post(`/order/cancel?orderNo=${this.order.orderNo}&reason=买家取消`);
              uni.hideLoading();
              if (result.code === 200) {
                uni.showToast({ title: '订单已取消', icon: 'success' });
                this.loadOrderDetail();
              } else {
                throw new Error(result.message);
              }
            } catch (e) {
              uni.hideLoading();
              uni.showToast({ title: e.message || '取消失败', icon: 'none' });
            }
          }
        }
      });
    },

    // 立即支付（直接调起支付）
    async handlePay() {
      if (this.isPaying) return;
	  
      // 收款码订单 暂不支持
      if (this.order.orderType === 9) {
        uni.showToast({ title: '请扫商家收款码支付', icon: 'none' });
        return;
      }
	  
      this.isPaying = true;

      try {
        // #ifdef APP-PLUS
        uni.showLoading({ title: '正在打开微信...' });
        await launchAppMiniProgramPay(this.order.orderNo, {
          returnPath: `/subpages/order/others/orderDetail?orderNo=${this.order.orderNo}`
        });
        uni.hideLoading();
        uni.showToast({
          title: '已打开微信支付页',
          icon: 'none',
          duration: 2500
        });
        return;
        // #endif

        // #ifdef H5
        uni.showLoading({ title: '正在发起支付...' });
        await launchH5MiniProgramPay(this.order.orderNo, {
          returnPath: `/subpages/order/others/orderDetail?orderNo=${this.order.orderNo}`
        });
        uni.hideLoading();
        return;
        // #endif

        uni.showLoading({ title: '正在发起支付...' });

        const wxLoginResult = await new Promise((resolve, reject) => {
          uni.login({
            provider: 'weixin',
            success: res => resolve(res),
            fail: err => reject(err)
          });
        });

        const res = await this.$post('/order/pay', {
          orderNo: this.order.orderNo,
          payMethod: 'DOUGONG',
          scene: 'MINI_PROGRAM',
          code: wxLoginResult.code
        }, { showError: false });

        uni.hideLoading();

        if (res.code === 200 && res.data) {
          const payData = res.data;

          let paymentParams = {};
          if (payData.payParams) {
            try {
              paymentParams = typeof payData.payParams === 'string'
                ? JSON.parse(payData.payParams)
                : payData.payParams;
            } catch (e) {
              console.error('【支付】解析 payParams 失败:', e);
            }
          }

          const finalPayParams = {
            timeStamp: payData.timeStamp || paymentParams.timeStamp,
            nonceStr: payData.nonceStr || paymentParams.nonceStr,
            package: payData.package || paymentParams.package,
            signType: payData.signType || paymentParams.signType || 'RSA',
            paySign: payData.paySign || paymentParams.paySign
          };

          await this.invokeDouhongPayment(finalPayParams);
        } else {
          throw new Error(res.message || '发起支付失败');
        }
      } catch (error) {
        uni.hideLoading();
        console.error('【支付】支付失败:', error);
        const errorMsg = error.message || '';
        if (errorMsg.includes('未开通商户') || errorMsg.includes('未开通收款') || errorMsg.includes('请先进件')) {
          this.showMerchantTipModal = true;
          this.generateShareImage();
        } else {
          uni.showModal({
            title: '提示',
            content: errorMsg || '支付失败，请重试',
            showCancel: false
          });
        }
      } finally {
        this.isPaying = false;
      }
    },

    // 调起斗虹支付
    async invokeDouhongPayment(payData) {
      const DouhongPayment = (await import('@/utils/douhongPayment.js')).default;

      try {
        uni.showLoading({ title: '正在调起支付...', mask: true });

        await DouhongPayment.invokeMiniProgramPayment(payData);

        uni.hideLoading();

        await confirmPayThenRedirect(this, {
          orderNo: this.order.orderNo,
          totalAmount: this.order.totalAmount || this.order.paymentAmount
        });
      } catch (error) {
        uni.hideLoading();
        console.error('【支付】支付失败:', error);

        if (error.type === 'cancel') {
          uni.showToast({ title: '已取消支付', icon: 'none' });
        } else {
          const errorMessage = DouhongPayment.getUserFriendlyError(error);
          uni.showToast({ title: errorMessage || '支付失败，请重试', icon: 'none' });
        }
      }
    },

    // 申请退款
    applyRefund() {
      uni.navigateTo({
        url: `/subpages/order/refundApply/refundApply?orderNo=${this.order.orderNo}`
      });
    },

    copyPickupCode() {
      const code = this.order.pickupVerifyCode;
      if (!code) return;
      uni.setClipboardData({
        data: String(code),
        success: () => uni.showToast({ title: '已复制核销码', icon: 'success' })
      });
    },
    async generatePickupQr() {
      this.pickupQrImagePath = '';
      const code = this.order && this.order.pickupVerifyCode;
      if (!code || this.order.pickupVerified) return;
      try {
        this.pickupQrImagePath = await drawVerifyQrcode({
          vm: this,
          text: String(code),
          canvasId: 'orderPickupQrCanvas',
          size: 200
        });
      } catch (e) {
        console.warn('自提核销二维码生成失败', e);
      }
    },
    async savePickupQr() {
      if (!this.pickupQrImagePath) {
        uni.showToast({ title: '二维码未就绪', icon: 'none' });
        return;
      }
      try {
        await saveImageToAlbum(this.pickupQrImagePath);
        uni.showToast({ title: '已保存到相册', icon: 'success' });
      } catch (e) {
        uni.showToast({ title: '保存失败', icon: 'none' });
      }
    },

    openPickupLocation() {
      if (!this.order.pickupLatitude || !this.order.pickupLongitude) {
        uni.showToast({ title: '暂无地图坐标', icon: 'none' });
        return;
      }
      uni.openLocation({
        latitude: Number(this.order.pickupLatitude),
        longitude: Number(this.order.pickupLongitude),
        name: this.order.pickupWarehouseName || this.order.pickupPointName || '提货点',
        address: this.order.pickupPointAddress || ''
      });
    },

    openVerifyPickup() {
      this.verifyCodeInput = '';
      uni.showModal({
        title: '核销自提',
        editable: true,
        placeholderText: '请输入买家核销码',
        success: async (res) => {
          if (!res.confirm) return;
          const code = (res.content || '').trim();
          if (!code) {
            uni.showToast({ title: '请输入核销码', icon: 'none' });
            return;
          }
          try {
            uni.showLoading({ title: '核销中...' });
            const result = await this.$post(
              `/order/pickup/verify?orderNo=${encodeURIComponent(this.order.orderNo)}&verifyCode=${encodeURIComponent(code)}`
            );
            uni.hideLoading();
            if (result && (result.code === 200 || result.success)) {
              uni.showToast({ title: '核销成功', icon: 'success' });
              this.loadOrderDetail();
            } else {
              uni.showToast({ title: (result && (result.message || result.msg)) || '核销失败', icon: 'none' });
            }
          } catch (e) {
            uni.hideLoading();
            uni.showToast({ title: (e && e.message) || '核销失败', icon: 'none' });
          }
        }
      });
    },

    // 去发货
    shipOrder() {
      uni.navigateTo({
        url: `/subpages/order/ship?orderNo=${this.order.orderNo}`
      });
    },

    // 查看物流
    viewLogistics() {
      uni.navigateTo({
        url: `/subpages/order/others/logisticsDetail?orderNo=${this.order.orderNo}`
      });
    },

    // 确认收货
    async confirmReceive() {
      uni.showModal({
        title: '确认收货',
        content: '请确认已收到商品',
        success: async (res) => {
          if (res.confirm) {
            try {
              uni.showLoading({ title: '处理中...' });
              const result = await this.$post(`/order/receive?orderNo=${this.order.orderNo}`);
              uni.hideLoading();
              if (result.code === 200) {
                uni.showToast({ title: '确认收货成功', icon: 'success' });
                this.loadOrderDetail();
              } else {
                throw new Error(result.message);
              }
            } catch (e) {
              uni.hideLoading();
              uni.showToast({ title: e.message || '操作失败', icon: 'none' });
            }
          }
        }
      });
    },

    // 再次购买
    buyAgain() {
      if (this.orderItems.length > 0) {
        const item = this.orderItems[0];
        const confirmData = {
          source: 'buyNow',
          sellerId: this.order.sellerId || null,
          items: [{
            productId: item.productId,
            productName: item.productName || '',
            productImage: item.productImage || '',
            specText: item.productSpec || '',
            price: item.unitPrice,
            quantity: item.quantity || 1
          }]
        };
        uni.navigateTo({
          url: `/subpages/order/confirm?data=${encodeURIComponent(JSON.stringify(confirmData))}`
        });
      }
    },

    // 删除订单
    async deleteOrder() {
      uni.showModal({
        title: '删除订单',
        content: '确定要删除此订单吗？',
        success: async (res) => {
          if (res.confirm) {
            try {
              uni.showLoading({ title: '处理中...' });
              const result = await this.$post(`/order/delete?orderNo=${this.order.orderNo}`);
              uni.hideLoading();
              if (result.code === 200) {
                uni.showToast({ title: '订单已删除', icon: 'success' });
                setTimeout(() => uni.navigateBack(), 1500);
              } else {
                throw new Error(result.message);
              }
            } catch (e) {
              uni.hideLoading();
              uni.showToast({ title: e.message || '删除失败', icon: 'none' });
            }
          }
        }
      });
    },

    // 撤销退款
    async cancelRefund() {
      uni.showModal({
        title: '撤销退款',
        content: '确定要撤销退款申请吗？',
        success: async (res) => {
          if (res.confirm) {
            try {
              uni.showLoading({ title: '处理中...' });
              const result = await this.$post(`/order/refund/cancel?refundNo=${this.order.refundNo}`);
              uni.hideLoading();
              if (result.code === 200) {
                uni.showToast({ title: '已撤销退款', icon: 'success' });
                this.loadOrderDetail();
              } else {
                throw new Error(result.message);
              }
            } catch (e) {
              uni.hideLoading();
              uni.showToast({ title: e.message || '操作失败', icon: 'none' });
            }
          }
        }
      });
    },

    // 修改退款申请
    modifyRefund() {
      uni.navigateTo({
        url: `/subpages/order/refundApply/refundApply?orderNo=${this.order.orderNo}&modify=true&refundNo=${this.order.refundNo || ''}`
      });
    },

    // 申请平台介入
    async applyIntervention() {
      uni.showModal({
        title: '申请平台介入',
        placeholderText: '请输入申请介入的原因',
        editable: true,
        success: async (res) => {
          if (res.confirm) {
            const reason = res.content || '与卖家协商不成';
            try {
              uni.showLoading({ title: '提交中...' });
              const result = await this.$post('/order/refund/intervention', {
                refundNo: this.order.refundNo,
                reason: reason
              });
              uni.hideLoading();
              if (result.code === 200) {
                uni.showToast({ title: '已申请平台介入', icon: 'success' });
                this.loadOrderDetail();
              } else {
                throw new Error(result.message);
              }
            } catch (e) {
              uni.hideLoading();
              uni.showToast({ title: e.message || '申请失败', icon: 'none' });
            }
          }
        }
      });
    },

    // 卖家同意退款 - 弹出金额调整弹窗
    approveRefund() {
      const maxAmount = this.order.refundAmount || this.order.totalAmount;
      this.agreeRefundAmount = maxAmount ? maxAmount.toString() : '';
      this.showAgreeDialog = true;
    },

    // 确认同意退款（从弹窗提交）
    confirmAgreeRefund() {
      const amount = Number(this.agreeRefundAmount);
      const maxAmount = Number(this.order.refundAmount || this.order.totalAmount);
      if (isNaN(amount) || amount <= 0) {
        uni.showToast({ title: '请输入有效的退款金额', icon: 'none' });
        return;
      }
      if (amount > maxAmount) {
        uni.showToast({ title: '退款金额不能超过申请金额', icon: 'none' });
        return;
      }
      this.showAgreeDialog = false;
      this.doAgreeRefund(amount);
    },

    // 执行同意退款
    async doAgreeRefund(refundAmount) {
      try {
        uni.showLoading({ title: '处理中...' });
        const params = {
          orderNo: this.order.orderNo
        };
        if (refundAmount != null) {
          params.refundAmount = refundAmount;
        }
        const result = await this.$post('/order/refund/seller/agree', params);
        uni.hideLoading();
        if (result.code === 200) {
          uni.showToast({ title: '已同意退款', icon: 'success' });
          this.loadOrderDetail();
        } else {
          throw new Error(result.message);
        }
      } catch (e) {
        uni.hideLoading();
        uni.showToast({ title: e.message || '操作失败', icon: 'none' });
      }
    },

    // 卖家拒绝退款
    rejectRefund() {
      uni.navigateTo({
        url: `/subpages/order/others/rejectRefund?orderNo=${this.order.orderNo}`
      });
    },

    // 填写退货物流
    fillReturnLogistics() {
      if (this.order.refundNo) {
        uni.navigateTo({
          url: `/subpages/order/others/returnShipping?refundNo=${this.order.refundNo}`
        });
      } else {
        uni.showToast({ title: '退款单号异常', icon: 'none' });
      }
    },

    // 卖家确认收到退货
    confirmReturnReceipt() {
      uni.showModal({
        title: '确认收货',
        content: '请确认已收到买家退回的商品，确认后将自动退款给买家。',
        success: async (res) => {
          if (res.confirm) {
            try {
              const result = await this.$post(`/order/refund/seller/confirmReturn?refundNo=${this.order.refundNo}`);
              if (result.code === 200) {
                uni.showToast({ title: '确认成功，退款中', icon: 'success' });
                setTimeout(() => {
                  this.loadOrderDetail();
                }, 1500);
              } else {
                uni.showToast({ title: result.message || '操作失败', icon: 'none' });
              }
            } catch (err) {
              console.error('确认收货失败:', err);
              uni.showToast({ title: '操作失败', icon: 'none' });
            }
          }
        }
      });
    },

    // 卖家拒绝收货
    rejectReturnReceipt() {
      uni.showModal({
        title: '拒绝收货',
        placeholderText: '请输入拒绝收货的原因',
        editable: true,
        success: async (res) => {
          if (res.confirm) {
            const reason = res.content;
            if (!reason || !reason.trim()) {
              uni.showToast({ title: '请输入拒绝原因', icon: 'none' });
              return;
            }
            try {
              uni.showLoading({ title: '提交中...' });
              const result = await this.$post('/order/refund/seller/rejectReturn', {
                refundNo: this.order.refundNo,
                reason: reason
              });
              uni.hideLoading();
              if (result.code === 200) {
                uni.showToast({ title: '已拒绝收货', icon: 'success' });
                this.loadOrderDetail();
              } else {
                throw new Error(result.message);
              }
            } catch (e) {
              uni.hideLoading();
              uni.showToast({ title: e.message || '操作失败', icon: 'none' });
            }
          }
        }
      });
    },

    // 再来一单
    reorder() {
      const firstItem = this.orderItems[0];
      if (firstItem && firstItem.productId) {
        const confirmData = {
          source: 'buyNow',
          sellerId: this.order.sellerId || null,
          items: [{
            productId: firstItem.productId,
            productName: firstItem.productName || '',
            productImage: firstItem.productImage || '',
            specText: firstItem.productSpec || '',
            price: firstItem.unitPrice,
            quantity: firstItem.quantity || 1
          }]
        };
        uni.navigateTo({
          url: `/subpages/order/confirm?data=${encodeURIComponent(JSON.stringify(confirmData))}`
        });
      } else {
        uni.switchTab({ url: '/pages/index/index' });
      }
    },

    // 卖家主动退款
    sellerRefund() {
      uni.showModal({
        title: '确认退款',
        content: `确定要对此订单进行全额退款吗？退款后不可撤销。`,
        success: async (modalRes) => {
          if (modalRes.confirm) {
            try {
              uni.showLoading({ title: '处理中...' });
              const res = await this.$post('/order/refund/seller/initiate', {
                orderNo: this.order.orderNo,
                reason: '卖家主动退款'
              });
              uni.hideLoading();
              if (res && (res.code === 200 || res.success) && res.data !== false) {
                uni.showToast({ title: '退款成功', icon: 'success' });
                this.loadOrderDetail();
              } else {
                uni.showToast({ title: (res && (res.message || res.msg)) || '退款失败', icon: 'none' });
              }
            } catch (e) {
              uni.hideLoading();
              const msg = (e && (e.message || e.msg)) || '退款失败';
              uni.showToast({ title: msg, icon: 'none' });
            }
          }
        }
      });
    },

    // 查询介入记录
    async loadInterventionInfo() {
      try {
        const res = await this.$get(`/order/intervention/by-order/${this.orderNo}`);
        if (res.code === 200 && res.data) {
          this.interventionData = res.data;
        }
      } catch (e) {
        // 无介入记录，静默处理
        this.interventionData = null;
      }
    },

    // 查询卖家用户信息
    async loadSellerInfo(sellerId) {
      if (!sellerId || sellerId <= 0) return;
      try {
        const res = await this.$get(`/user/profile/${sellerId}`, {}, { showLoading: false, showError: false });
        if (res && res.code === 200 && res.data) {
          const data = res.data;
          let avatarUrl = '';
          if (data.avatarName) {
            avatarUrl = imageUtil.getImageUrl(data.avatarName);
          }
          this.sellerInfo = {
            nickname: data.nickname || '商家',
            avatar: avatarUrl
          };
        }
      } catch (e) {
        console.warn('获取卖家信息失败:', e);
      }
    },

    // 修改物流信息（卖家）
    editLogistics() {
      uni.navigateTo({
        url: `/subpages/order/ship?orderNo=${this.order.orderNo}&edit=true`
      });
    },

    // 查看售后详情
    goToRefundDetail() {
      uni.navigateTo({
        url: `/subpages/order/refundDetail/refundDetail?orderNo=${this.order.orderNo}`
      });
    },

    // 查看介入详情
    goToInterventionDetail() {
      uni.navigateTo({
        url: `/subpages/order/interventionDetail/interventionDetail?orderNo=${this.order.orderNo}`
      });
    },

    // 跳转店铺页
    goToShop() {
      if (this.order.sellerId) {
        uni.navigateTo({
          url: `/subpages/user/user?userId=${this.order.sellerId}`
        });
      }
    },

    // 跳转订单类型对应页面（会员/代理商购买页）
    goToOrderTypePage() {
      const t = this.order.orderType;
      if (t === 2 || t === 4) {
        uni.navigateTo({ url: '/subpages/mine/vipmember/vipmember' });
      } else if (t === 3 || t === 5) {
        uni.navigateTo({ url: '/subpages/kami/buyCard' });
      }
    },

    // 跳转商品详情（根据订单类型跳不同页面）
    goToProduct(item) {
      const t = this.order.orderType;
      if (t === 2 || t === 4) {
        uni.navigateTo({ url: '/subpages/mine/vipmember/vipmember' });
      } else if (t === 3 || t === 5) {
        uni.navigateTo({ url: '/subpages/kami/buyCard' });
      } else if (item.productId) {
        uni.navigateTo({
          url: `/subpages/shop/productDetail/productDetail?id=${item.productId}`
        });
      }
    },

    /**
     * 生成分享图片（Canvas绘制）
     */
    generateShareImage() {
      const totalAmount = this.order.totalAmount ? Number(this.order.totalAmount).toFixed(2) : '0.00';
      const ctx = uni.createCanvasContext('shareCanvas', this);
      const w = 500, h = 400;

      ctx.setFillStyle('#ffffff');
      ctx.fillRect(0, 0, w, h);

      ctx.setStrokeStyle('#07c160');
      ctx.setLineWidth(2);
      ctx.strokeRect(20, 20, w - 40, h - 40);

      ctx.setFillStyle('#333333');
      ctx.setFontSize(30);
      ctx.setTextAlign('center');
      ctx.fillText('我的订单无法在线支付', w / 2, 120);

      ctx.setFillStyle('#999999');
      ctx.setFontSize(24);
      ctx.fillText('待付金额', w / 2 - 60, 180);

      ctx.setFillStyle('#ff4d4f');
      ctx.setFontSize(30);
      ctx.setTextAlign('left');
      ctx.fillText(`¥${totalAmount}`, w / 2, 180);

      const btnW = 240, btnH = 60;
      const btnX = (w - btnW) / 2, btnY = 230;
      const btnR = 30;
      ctx.setFillStyle('#07c160');
      ctx.beginPath();
      ctx.moveTo(btnX + btnR, btnY);
      ctx.lineTo(btnX + btnW - btnR, btnY);
      ctx.arcTo(btnX + btnW, btnY, btnX + btnW, btnY + btnR, btnR);
      ctx.lineTo(btnX + btnW, btnY + btnH - btnR);
      ctx.arcTo(btnX + btnW, btnY + btnH, btnX + btnW - btnR, btnY + btnH, btnR);
      ctx.lineTo(btnX + btnR, btnY + btnH);
      ctx.arcTo(btnX, btnY + btnH, btnX, btnY + btnH - btnR, btnR);
      ctx.lineTo(btnX, btnY + btnR);
      ctx.arcTo(btnX, btnY, btnX + btnR, btnY, btnR);
      ctx.closePath();
      ctx.fill();

      ctx.setFillStyle('#ffffff');
      ctx.setFontSize(26);
      ctx.setTextAlign('center');
      ctx.fillText('开通在线收款', w / 2, btnY + 38);

      ctx.draw(false, () => {
        setTimeout(() => {
          uni.canvasToTempFilePath({
            canvasId: 'shareCanvas',
            success: (res) => {
              this.shareImagePath = res.tempFilePath;
            },
            fail: (err) => {
              console.error('[订单详情] 分享图片生成失败:', err);
            }
          }, this);
        }, 300);
      });
    },

    // 分享订单（APP 和 H5 端）
    handleShareOrder() {
      const shareData = this.getOrderShareData();
      if (!shareData) return;
      // #ifdef APP-PLUS || APP
      shareMiniProgramToWeChatFriend({
        title: shareData.title,
        summary: shareData.title,
        imageUrl: shareData.imageUrl || '',
        path: shareData.path
      }).catch(() => {});
      // #endif

      // #ifdef H5
      this.h5ShareOrder(shareData);
      // #endif
    },

    // 获取订单分享数据（复用 onShareAppMessage 逻辑）
    getOrderShareData() {
      if (this.showMerchantTipModal) {
        return {
          title: 'Hi 老板，可以开通在线收款吗？我想直接在线付款！',
          path: '/subpages/maincertification/maincertification',
          imageUrl: this.shareImagePath || ''
        };
      }
      return shareMixin.onShareAppMessage.call(this);
    },

    // H5 端分享订单
    async h5ShareOrder(shareData) {
      const h5Url = `${window.location.origin}/#${shareData.path}`;

      if (navigator.share) {
        try {
          await navigator.share({
            title: shareData.title,
            url: h5Url,
          });
          uni.showToast({ title: '分享成功', icon: 'success' });
        } catch (err) {
          if (err.name !== 'AbortError') {
            console.error('Web Share 失败:', err);
            this.copyOrderLink(h5Url);
          }
        }
      } else {
        this.copyOrderLink(h5Url);
      }
    },

    // H5 降级：复制链接
    copyOrderLink(url) {
      if (navigator.clipboard) {
        navigator.clipboard.writeText(url).then(() => {
          uni.showToast({ title: '链接已复制，去粘贴分享吧', icon: 'none', duration: 2000 });
        }).catch(() => {
          uni.showToast({ title: '复制失败', icon: 'none' });
        });
      } else {
        const input = document.createElement('input');
        input.value = url;
        input.style.position = 'fixed';
        input.style.opacity = '0';
        document.body.appendChild(input);
        input.select();
        try {
          document.execCommand('copy');
          uni.showToast({ title: '链接已复制，去粘贴分享吧', icon: 'none', duration: 2000 });
        } catch (e) {
          uni.showToast({ title: '复制失败', icon: 'none' });
        }
        document.body.removeChild(input);
      }
    },
  },
  
  onShareAppMessage() {
    if (this.showMerchantTipModal) {
      return {
        title: 'Hi 老板，可以开通在线收款吗？我想直接在线付款！',
        path: '/subpages/maincertification/maincertification',
        imageUrl: this.shareImagePath || ''
      };
    }
    // 非商户弹窗场景，走 shareMixin 的默认分享逻辑
    return shareMixin.onShareAppMessage.call(this);
  },
};
</script>

<style lang="scss" scoped>
.marketing-seckill-label { color:#fff;background:#ef5ccf;border-radius:6rpx;padding:3rpx 7rpx;margin-right:8rpx;font-size:22rpx; }
.order-detail-container {
  min-height: 100vh;
  background-color: #f5f5f5;
  padding-bottom: 120rpx;
}

.loading-container {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 60vh;
}

.loading-text {
  margin-top: 20rpx;
  color: #999;
  font-size: 28rpx;
}

/* 状态头部 */
.status-header {
  padding: 30rpx;
  color: #fff;
  background: linear-gradient(135deg, #ff9500, #ff6700);

  &.pending-payment { background: linear-gradient(135deg, #ff9500, #ff6700); }
  &.pending-shipment { background: linear-gradient(135deg, #2979ff, #1976d2); }
  &.pending-receipt { background: linear-gradient(135deg, #2979ff, #1976d2); }
  &.completed { background: linear-gradient(135deg, #19be6b, #18b566); }
  &.cancelled { background: linear-gradient(135deg, #909399, #606266); }
  &.refund-requested,
  &.refunding { background: linear-gradient(135deg, #ff5500, #e64a19); }
  &.refunded,
  &.return-completed { background: linear-gradient(135deg, #19be6b, #18b566); }
  &.return-requested,
  &.returning,
  &.return-refunding { background: linear-gradient(135deg, #ff9500, #ff6700); }
  &.intervention { background: linear-gradient(135deg, #ff5500, #e64a19); }
  &.partial-refunded { background: linear-gradient(135deg, #ff9500, #ff6700); }
}

.status-info {
  display: flex;
  flex-direction: column;
}

.status-title {
  font-size: 36rpx;
  font-weight: bold;
  margin-bottom: 10rpx;
}

.status-desc {
  font-size: 26rpx;
  opacity: 0.9;
}

.countdown {
  font-size: 24rpx;
  opacity: 0.8;
  margin-top: 15rpx;
}

/* 收货地址 */
.address-card {
  margin: 20rpx;
  background: #fff;
  border-radius: 16rpx;
}

.address-card-body {
  display: flex;
  align-items: flex-start;
  padding: 30rpx;
}

.address-icon-wrap {
  width: 56rpx;
  height: 56rpx;
  background: #fff5ee;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  margin-right: 20rpx;
  margin-top: 4rpx;
}

.address-info {
  flex: 1;
  min-width: 0;
}

.address-top {
  display: flex;
  align-items: center;
  margin-bottom: 12rpx;
}

.address-name {
  font-size: 30rpx;
  color: #333;
  font-weight: 600;
  margin-right: 20rpx;
}

.address-phone {
  font-size: 28rpx;
  color: #666;
}

.address-text {
  font-size: 26rpx;
  color: #999;
  line-height: 1.5;
  word-break: break-all;
}

.address-copy-btn {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-left: 10rpx;
  margin-top: 4rpx;
}

.address-copy-text {
  font-size: 26rpx;
  color: #2979ff;
}

.identity-summary {
  display: flex;
  align-items: center;
  padding: 0 30rpx 26rpx 106rpx;
}

.identity-summary-label {
  flex-shrink: 0;
  margin-right: 16rpx;
  font-size: 24rpx;
  color: #999;
}

.identity-summary-value {
  min-width: 0;
  font-size: 24rpx;
  color: #666;
  word-break: break-all;
}

.pickup-card {
  margin: 20rpx;
  padding: 30rpx;
  background: #fff;
  border-radius: 16rpx;
}
.pickup-card-head {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin-bottom: 16rpx;
}
.pickup-card-title {
  font-size: 30rpx;
  font-weight: 600;
  color: #333;
}
.pickup-verified-tag,
.pickup-pending-tag {
  font-size: 22rpx;
  padding: 2rpx 12rpx;
  border-radius: 8rpx;
}
.pickup-verified-tag {
  color: #19be6b;
  background: rgba(25, 190, 107, 0.12);
}
.pickup-pending-tag {
  color: #ff9900;
  background: rgba(255, 153, 0, 0.12);
}
.pickup-row {
  display: flex;
  gap: 16rpx;
  padding: 10rpx 0;
}
.pickup-label {
  width: 110rpx;
  flex-shrink: 0;
  font-size: 26rpx;
  color: #999;
}
.pickup-value {
  flex: 1;
  font-size: 26rpx;
  color: #333;
  word-break: break-all;
}
.pickup-code-box {
  margin-top: 20rpx;
  padding: 24rpx;
  border-radius: 12rpx;
  background: #fff7f0;
  text-align: center;
  position: relative;
}
.pickup-code-label {
  display: block;
  font-size: 24rpx;
  color: #999;
}
.pickup-qr-image {
  width: 320rpx;
  height: 320rpx;
  margin: 16rpx auto 0;
  display: block;
  background: #fff;
  border-radius: 8rpx;
}
.pickup-qr-canvas-hidden {
  position: fixed;
  left: -9999px;
  top: -9999px;
  width: 200px;
  height: 200px;
}
.pickup-code-actions {
  display: flex;
  justify-content: center;
  gap: 40rpx;
  margin-top: 12rpx;
}
.pickup-code-value {
  display: block;
  margin-top: 10rpx;
  font-size: 48rpx;
  font-weight: 700;
  letter-spacing: 6rpx;
  color: #ff6700;
}
.pickup-code-copy {
  font-size: 24rpx;
  color: #3576f5;
}
.pickup-nav-link {
  margin-top: 20rpx;
  height: 64rpx;
  line-height: 64rpx;
  text-align: center;
  border-radius: 32rpx;
  background: #f2f6ff;
  color: #3576f5;
  font-size: 26rpx;
}

/* 退款信息 */
.refund-info-section {
  margin: 20rpx;
  padding: 30rpx;
  background: #fff;
  border-radius: 16rpx;
}

/* 售后/介入 区域标题带按钮 */
.section-header-with-btn {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20rpx;

  .section-title {
    margin-bottom: 0;
  }
}

.section-link-btn {
  display: flex;
  align-items: center;
  gap: 4rpx;
}

.section-link-text {
  font-size: 26rpx;
  color: #ff6700;
}

/* 介入信息 */
.intervention-info-section {
  margin: 20rpx;
  padding: 30rpx;
  background: #fff;
  border-radius: 16rpx;
}

.intervention-status-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
  padding: 20rpx;
  background: #fff5ee;
  border-radius: 12rpx;
}

.intervention-status-text {
  font-size: 28rpx;
  color: #ff6700;
  font-weight: 500;
}

.section-title {
  font-size: 30rpx;
  font-weight: bold;
  color: #333;
  margin-bottom: 20rpx;
  display: block;
}

.refund-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 15rpx 0;
  border-bottom: 1rpx solid #f5f5f5;

  &:last-child {
    border-bottom: none;
  }

  &.reject-item {
    background-color: #fff7e6;
    padding: 20rpx;
    margin: -10rpx -10rpx 10rpx -10rpx;
    border-radius: 8rpx;
    border: 1rpx solid #ffd591;
  }
}

.reject-reason {
  color: #ff5500 !important;
  font-weight: 500;
}

.label {
  font-size: 28rpx;
  color: #666;
  min-width: 160rpx;
  flex-shrink: 0;
}

.value {
  font-size: 28rpx;
  color: #333;

  &.highlight {
    color: #ff5500;
    font-weight: bold;
  }

  &.clickable {
    color: #333;
  }
}

/* 商品信息 */
.product-section {
  margin: 20rpx;
  padding: 30rpx;
  background: #fff;
  border-radius: 16rpx;
}

.shop-name-row {
  display: flex;
  align-items: center;
  gap: 10rpx;
  padding-bottom: 20rpx;
  border-bottom: 1rpx solid #f5f5f5;
  margin-bottom: 10rpx;
}

.seller-avatar {
  width: 48rpx;
  height: 48rpx;
  border-radius: 50%;
  flex-shrink: 0;
}

.seller-avatar-default {
  width: 48rpx;
  height: 48rpx;
  border-radius: 50%;
  background: #f5f5f5;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.order-type-badge {
  width: 48rpx;
  height: 48rpx;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;

  &.badge-member {
    background: linear-gradient(135deg, #ff9500, #ff6700);
  }

  &.badge-agent {
    background: linear-gradient(135deg, #2979ff, #1976d2);
  }
}

.shop-name {
  font-size: 28rpx;
  color: #333;
  font-weight: 600;
  flex: 1;
}

.product-item {
  display: flex;
  padding: 20rpx 0;
  border-bottom: 1rpx solid #f5f5f5;

  &:last-child {
    border-bottom: none;
  }
}

.product-image {
  width: 160rpx;
  height: 160rpx;
  border-radius: 12rpx;
  margin-right: 20rpx;
}

.product-detail {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.product-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
}

.product-name {
  font-size: 28rpx;
  color: #333;
  flex: 1;
  line-height: 1.4;
  display: -webkit-box;
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
  overflow: hidden;
}

.product-price {
  font-size: 28rpx;
  color: #ff5500;
  font-weight: bold;
  margin-left: 20rpx;
}

.product-spec {
  font-size: 24rpx;
  color: #999;
  margin: 10rpx 0;
}

.product-count-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.product-count {
  font-size: 24rpx;
  color: #999;
}

.refund-tag {
  font-size: 22rpx;
  color: #ff7d00;
  background-color: #fff7e6;
  padding: 6rpx 16rpx;
  border-radius: 20rpx;
  border: 1rpx solid #ffd591;
}

/* 价格信息（合并在商品卡片内） */
.price-summary {
  padding-top: 20rpx;
  margin-top: 10rpx;
}

.price-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10rpx 0;
}

.price-label {
  font-size: 26rpx;
  color: #999;
}

.price-val {
  font-size: 26rpx;
  color: #333;
}

.total-row {
  padding-top: 16rpx;
  margin-top: 6rpx;
  border-top: 1rpx solid #f5f5f5;
}

.total-amount {
  font-size: 36rpx;
  color: #ff5500;
  font-weight: 700;
}

/* 订单信息 */
.order-info-section,
.logistics-section,
.return-address-section {
  margin: 20rpx;
  padding: 30rpx;
  background: #fff;
  border-radius: 16rpx;
}

.info-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 15rpx 0;
  border-bottom: 1rpx solid #f5f5f5;

  &:last-child {
    border-bottom: none;
  }
}

.value-row {
  display: flex;
  align-items: center;
}

.copy-btn {
  font-size: 24rpx;
  color: #2979ff;
  margin-left: 20rpx;
}

.link {
  color: #999;
}

.address-content {
  padding: 20rpx 0;

  .address-name-row {
    display: flex;
    align-items: center;
    gap: 16rpx;
    margin-bottom: 12rpx;

    .address-name {
      font-size: 30rpx;
      color: #333;
      font-weight: bold;
    }

    .address-phone {
      font-size: 28rpx;
      color: #666;
    }
  }

  .address-detail-row {
    .address-text {
      font-size: 26rpx;
      color: #666;
      line-height: 1.6;
    }
  }
}

.copy-address-bar {
  display: flex;
  align-items: center;
  justify-content: center;
  padding-top: 16rpx;
  border-top: 1rpx solid #f5f5f5;

  .copy-address-text {
    font-size: 26rpx;
    color: #2979ff;
  }
}

/* 底部按钮 */
.footer-bar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 100;
  background: #fff;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16rpx 24rpx;
  padding-bottom: calc(16rpx + env(safe-area-inset-bottom));
  box-shadow: 0 -2rpx 10rpx rgba(0, 0, 0, 0.05);
}

.footer-left {
  display: flex;
  align-items: center;
  gap: 24rpx;
  flex-shrink: 0;
}

.footer-icon-wrap {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 0;
  margin: 0;
  background: none;
  border: none;
  line-height: 1;
  min-width: 80rpx;
}

.share-btn-wrap {
  &::after {
    display: none;
  }
}

.footer-icon-label {
  font-size: 20rpx;
  color: #999;
  margin-top: 4rpx;
}

.footer-btn-row {
  display: flex;
  align-items: center;
  gap: 16rpx;
}

.footer-btn {
  height: 64rpx;
  line-height: 62rpx;
  border-radius: 32rpx;
  font-size: 26rpx;
  padding: 0 28rpx;
  border: none;
  white-space: nowrap;
  box-sizing: border-box;

  &.primary {
    background: linear-gradient(135deg, #ff9500, #ff6700);
    color: #fff;
  }

  &.default {
    background: #fff;
    color: #ff6700;
    border: 1rpx solid #ff6700;
  }

  &.ghost {
    background: #fff;
    color: #666;
    border: 1rpx solid #dcdee0;
  }
}

/* 物流信息卡片 */
.logistics-card {
  display: flex;
  align-items: center;
  padding: 24rpx;
  background-color: #fafafa;
  border-radius: 12rpx;

  .logistics-icon-wrap {
    width: 72rpx;
    height: 72rpx;
    background: linear-gradient(135deg, #fff5ee, #ffe8d6);
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
  }

  .logistics-info {
    flex: 1;
    display: flex;
    flex-direction: column;
    gap: 10rpx;
    margin-left: 20rpx;
    overflow: hidden;

    .logistics-row {
      display: flex;
      align-items: center;
      justify-content: space-between;
    }

    .logistics-label {
      font-size: 26rpx;
      color: #999;
      flex-shrink: 0;
      margin-right: 16rpx;
    }

    .logistics-value {
      font-size: 26rpx;
      color: #333;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
      text-align: right;
    }

    .logistics-status {
      color: #ff6700;
      font-weight: bold;

      &.status-abnormal {
        color: #ee0a24;
      }
    }
  }

  .logistics-arrow {
    flex-shrink: 0;
    margin-left: 16rpx;
  }
}

.logistics-empty {
  display: flex;
  align-items: center;
  gap: 12rpx;
  padding: 24rpx;
  background-color: #fafafa;
  border-radius: 12rpx;

  .logistics-empty-text {
    font-size: 26rpx;
    color: #999;
  }
}

.logistics-edit-btn {
  height: 48rpx;
  line-height: 46rpx;
  font-size: 22rpx;
  color: #333;
  background: #fff;
  border: 1rpx solid #333;
  border-radius: 24rpx;
  padding: 0 24rpx;
  margin: 0;
}
.section-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20rpx;
  .section-title {
    margin-bottom: 0;
  }
}

/* 商户未开通收款弹窗 */
.merchant-tip-mask {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.5);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 999;
}

.merchant-tip-modal {
  width: 560rpx;
  background: #fff;
  border-radius: 24rpx;
  padding: 50rpx 40rpx 0;
  text-align: center;
}

.merchant-tip-title {
  font-size: 34rpx;
  font-weight: 600;
  color: #333;
  margin-bottom: 24rpx;
}

.merchant-tip-content {
  font-size: 30rpx;
  color: #333;
  line-height: 1.5;
  margin-bottom: 40rpx;
}

.merchant-tip-btns {
  display: flex;
  border-top: 1rpx solid #eee;
}

.merchant-tip-btn {
  flex: 1;
  height: 100rpx;
  line-height: 100rpx;
  font-size: 34rpx;

  &:active {
    background: #f5f5f5;
  }
}

.cancel-btn {
  color: #333;
  border-right: 1rpx solid #eee;
}

.confirm-btn {
  color: #ff6700;
  font-weight: 500;
}

.share-btn {
  background: none;
  border: none;
  margin: 0;
  padding: 0;
  border-radius: 0;
  box-sizing: border-box;

  &::after {
    display: none;
  }
}

.contact-sheet { background: #fff; padding: 20rpx 0 0 0; }
.contact-qrcode { padding: 20rpx 30rpx; display: flex; flex-direction: column; align-items: center; }
.contact-qrcode-img { width: 420rpx; height: 420rpx; background: #f6f6f6; border-radius: 20rpx; }
.contact-qrcode-tip { margin-top: 16rpx; color: #888; font-size: 24rpx; }
.contact-row { display: flex; align-items: center; padding: 24rpx 30rpx; border-top: 1rpx solid #f0f0f0; gap: 18rpx; }
.contact-label { width: 110rpx; color: #666; font-size: 26rpx; }
.contact-value { flex: 1; min-width: 0; color: #333; font-size: 28rpx; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.contact-action { color: #2d8cf0; font-size: 26rpx; padding: 10rpx 14rpx; border-radius: 12rpx; border: 1rpx solid #2d8cf0; }
.contact-action.primary { background: #2d8cf0; color: #fff; border-color: #2d8cf0; }
.contact-loading { width: 100%; text-align: center; color: #999; font-size: 26rpx; }
.contact-cancel { margin-top: 16rpx; background: #fff; padding: 26rpx 30rpx; text-align: center; color: #333; font-size: 30rpx; border-top: 12rpx solid #f5f5f5; }

/* 卖家同意退款弹窗 */
.agree-dialog { padding: 40rpx 36rpx 36rpx; width: 560rpx; }
.agree-dialog-title { font-size: 32rpx; font-weight: bold; text-align: center; margin-bottom: 32rpx; color: #333; }
.agree-amount-area { display: flex; align-items: baseline; justify-content: center; padding: 24rpx 0 20rpx; border-bottom: 2rpx solid #eee; }
.agree-amount-prefix { font-size: 40rpx; color: #333; font-weight: bold; margin-right: 8rpx; }
.agree-amount-input { width: 280rpx; font-size: 56rpx; color: #333; font-weight: bold; height: 80rpx; border: none; background: transparent; text-align: center; }
.agree-origin { font-size: 24rpx; color: #999; text-align: center; margin-top: 16rpx; }
.agree-tip { color: #ff9500; font-size: 24rpx; text-align: center; margin-top: 8rpx; }
.agree-dialog-btns { display: flex; margin-top: 36rpx; gap: 20rpx; }
.agree-btn { flex: 1; height: 76rpx; line-height: 76rpx; border-radius: 38rpx; font-size: 28rpx; text-align: center; border: none; }
.agree-btn::after { border: none; }
.agree-btn.cancel { background: #f5f5f5; color: #666; }
.agree-btn.confirm { background: linear-gradient(135deg, #ff9500, #ff6700); color: #fff; }

.no-permission-dialog {
  width: 560rpx;
  padding: 48rpx 40rpx 36rpx;
  text-align: center;
}
.no-permission-title {
  font-size: 34rpx;
  font-weight: bold;
  color: #333;
  margin-bottom: 16rpx;
}
.no-permission-desc {
  font-size: 26rpx;
  color: #999;
  margin-bottom: 40rpx;
}
.no-permission-btn {
  height: 80rpx;
  line-height: 80rpx;
  border-radius: 40rpx;
  background: linear-gradient(135deg, #ff9500, #ff6700);
  color: #fff;
  font-size: 28rpx;
  border: none;
}
.no-permission-btn::after { border: none; }

.shop-avatar-icon {
  width: 48rpx;
  height: 48rpx;
  border-radius: 50%;
  margin-right: 16rpx;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;

  .avatar-text {
    font-size: 22rpx;
    font-weight: bold;
    color: #fff;
  }
}

.seller-avatar {
  background: linear-gradient(135deg, #4A9FF5, #3576F5);
}
</style>
