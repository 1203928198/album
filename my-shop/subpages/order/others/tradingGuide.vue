<template>
  <view class="trading-guide-container">
    <!-- 顶部导航 -->
    <view class="header">
      <text class="header-title">交易指南</text>
    </view>

    <!-- 指南内容 -->
    <view class="guide-content">
      <!-- 退款政策 -->
      <view class="guide-section">
        <text class="section-title">退款政策</text>
        <view class="guide-item">
          <text class="item-title">1. 退款条件</text>
          <text class="item-content">• 商品存在质量问题</text>
          <text class="item-content">• 商品与描述不符</text>
          <text class="item-content">• 商家服务态度恶劣</text>
          <text class="item-content">• 物流配送问题导致商品损坏</text>
        </view>
        <view class="guide-item">
          <text class="item-title">2. 不支持退款情况</text>
          <text class="item-content">• 无理由退货</text>
          <text class="item-content">• 商品已使用且影响二次销售</text>
          <text class="item-content">• 定制商品（除非质量问题）</text>
          <text class="item-content">• 虚拟商品（如充值卡、会员服务等）</text>
        </view>
      </view>

      <!-- 退款流程 -->
      <view class="guide-section">
        <text class="section-title">退款流程</text>
        <view class="process-list">
          <view class="process-item" v-for="(step, index) in refundProcess" :key="index">
            <view class="process-number">{{index + 1}}</view>
            <view class="process-content">
              <text class="process-title">{{step.title}}</text>
              <text class="process-desc">{{step.desc}}</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 维权说明 -->
      <view class="guide-section">
        <text class="section-title">维权说明</text>
        <view class="guide-item">
          <text class="item-title">何时可以申请维权？</text>
          <text class="item-content">• 卖家拒绝退款且理由不合理</text>
          <text class="item-content">• 卖家态度恶劣，拒绝沟通</text>
          <text class="item-content">• 商品存在严重质量问题</text>
          <text class="item-content">• 卖家虚假宣传，商品与描述严重不符</text>
        </view>
        <view class="guide-item">
          <text class="item-title">维权处理时间</text>
          <text class="item-content">• 平台将在3-5个工作日内处理</text>
          <text class="item-content">• 复杂情况可能需要7-10个工作日</text>
          <text class="item-content">• 处理结果将通过消息通知您</text>
        </view>
      </view>

      <!-- 常见问题 -->
      <view class="guide-section">
        <text class="section-title">常见问题</text>
        <view class="faq-list">
          <view class="faq-item" v-for="(faq, index) in faqList" :key="index">
            <view class="faq-question" @click="toggleFaq(index)">
              <text class="faq-text">{{faq.question}}</text>
              <text class="faq-icon" :class="{ open: faq.isOpen }">{{ faq.isOpen ? '∧' : '∨' }}</text>
            </view>
            <view class="faq-answer" v-show="faq.isOpen">
              <text class="faq-answer-text">{{faq.answer}}</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 联系客服 -->
      <view class="guide-section">
        <text class="section-title">联系客服</text>
        <view class="contact-info">
          <text class="contact-item">客服热线：400-123-4567</text>
          <text class="contact-item">服务时间：9:00-21:00</text>
          <text class="contact-item">在线客服：点击下方按钮</text>
        </view>
        <button class="contact-btn" @click="contactService">联系在线客服</button>
      </view>
    </view>
  </view>
</template>

<script>
export default {
  data() {
    return {
      refundProcess: [
        {
          title: '提交退款申请',
          desc: '在订单详情页面点击"申请退款"，选择退款原因并提交'
        },
        {
          title: '卖家处理',
          desc: '卖家收到申请后，将在24小时内处理您的退款申请'
        },
        {
          title: '退款到账',
          desc: '卖家同意后，退款将在1-3个工作日内原路返回到您的账户'
        },
        {
          title: '维权申请',
          desc: '如卖家拒绝退款，您可以在24小时后申请平台介入处理'
        }
      ],
      faqList: [
        {
          question: '退款多久能到账？',
          answer: '卖家同意退款后，退款将在1-3个工作日内原路返回到您的支付账户。',
          isOpen: false
        },
        {
          question: '可以部分退款吗？',
          answer: '可以。您可以选择部分商品退款，系统会自动计算退款金额。',
          isOpen: false
        },
        {
          question: '退款后还能评价吗？',
          answer: '可以。退款不影响您对商品和服务的评价权利。',
          isOpen: false
        },
        {
          question: '如何申请维权？',
          answer: '当卖家拒绝退款且理由不合理时，您可以在订单详情页面点击"我要维权"申请平台介入。',
          isOpen: false
        },
        {
          question: '维权需要提供什么材料？',
          answer: '建议提供商品照片、聊天记录、订单截图等相关证据，以便平台更好地处理您的维权申请。',
          isOpen: false
        }
      ]
    }
  },
  methods: {
    toggleFaq(index) {
      this.faqList[index].isOpen = !this.faqList[index].isOpen;
    },
    contactService() {
      uni.showToast({
        title: '正在连接客服...',
        icon: 'none'
      });
      
      setTimeout(() => {
        uni.showModal({
          title: '客服连接',
          content: '客服系统正在开发中，请稍后再试或拨打客服热线：400-123-4567',
          showCancel: false,
          confirmText: '知道了'
        });
      }, 1000);
    }
  }
}
</script>

<style lang="scss" scoped>
.trading-guide-container {
  min-height: 100vh;
  background-color: #f5f5f5;
  padding-bottom: 40rpx;
}

.header {
  background-color: #fff;
  padding: 20rpx 30rpx;
  text-align: center;
  border-bottom: 1rpx solid #f0f0f0;
}

.header-title {
  font-size: 36rpx;
  font-weight: bold;
  color: #333;
}

.guide-content {
  padding: 20rpx;
}

.guide-section {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;
}

.section-title {
  font-size: 32rpx;
  font-weight: bold;
  color: #333;
  display: block;
  margin-bottom: 20rpx;
}

.guide-item {
  margin-bottom: 30rpx;
}

.guide-item:last-child {
  margin-bottom: 0;
}

.item-title {
  font-size: 28rpx;
  font-weight: bold;
  color: #333;
  display: block;
  margin-bottom: 15rpx;
}

.item-content {
  font-size: 26rpx;
  color: #666;
  line-height: 1.6;
  display: block;
  margin-bottom: 8rpx;
}

.process-list {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}

.process-item {
  display: flex;
  align-items: flex-start;
}

.process-number {
  width: 40rpx;
  height: 40rpx;
  background-color: #3576f5;
  color: #fff;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 24rpx;
  font-weight: bold;
  margin-right: 20rpx;
  flex-shrink: 0;
}

.process-content {
  flex: 1;
}

.process-title {
  font-size: 28rpx;
  font-weight: bold;
  color: #333;
  display: block;
  margin-bottom: 8rpx;
}

.process-desc {
  font-size: 26rpx;
  color: #666;
  line-height: 1.5;
}

.faq-list {
  display: flex;
  flex-direction: column;
  gap: 20rpx;
}

.faq-item {
  border: 1rpx solid #e0e0e0;
  border-radius: 12rpx;
  overflow: hidden;
}

.faq-question {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 20rpx;
  background-color: #fafafa;
  cursor: pointer;
}

.faq-text {
  font-size: 28rpx;
  color: #333;
  flex: 1;
}

.faq-icon {
  font-size: 24rpx;
  color: #999;
  transition: transform 0.3s;
}

.faq-icon.open {
  transform: rotate(180deg);
}

.faq-answer {
  padding: 20rpx;
  border-top: 1rpx solid #e0e0e0;
  background-color: #fff;
}

.faq-answer-text {
  font-size: 26rpx;
  color: #666;
  line-height: 1.6;
}

.contact-info {
  margin-bottom: 30rpx;
}

.contact-item {
  font-size: 26rpx;
  color: #666;
  display: block;
  margin-bottom: 10rpx;
}

.contact-btn {
  width: 100%;
  height: 80rpx;
  background-color: #3576f5;
  color: #fff;
  border: none;
  border-radius: 40rpx;
  font-size: 32rpx;
  font-weight: bold;
}
</style> 