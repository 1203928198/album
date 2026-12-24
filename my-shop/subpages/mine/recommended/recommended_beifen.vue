<template>
  <view class="recommend-container">
    <!-- 邀请卡片 -->
    <view class="ac-ex-top-content"> 
<!--      <image class="ac-ex-top-image-phone" mode="widthFix" src="@/static/ac_top_title_image.png"></image>-->
      <image src="https://qaw.wwyxc.xyz/api/files/images/public/ac_top_title_image.png" class="ad-img" mode="widthFix"></image>
    </view>
    <!-- 收益卡片 -->
     <view class="ac-ex-award">
			<view class="ac-ex-award-detail">
				<view class="ac-money-text"> 
					<text class="ac-money-t-title">现金奖励</text>
					<text class="ac-line-m"></text>
					<text class="ac-money-t-tip">您已累积获得：<text class="ac-money-t-num">¥{{totalEarnings}}</text>元</text> 
				</view>
				<view class="ac-money-card">
					<view class="ac-money-n-text">好友注册180天内购买会员</view>
					<view class="ac-money-award-tip"> 
						<text class="ac-m-a-tip-w">您至高获得实付金额</text> 
						<text class="ac-m-a-tip-y">30%现金分成</text>
					</view>
					<image mode="widthFix" class="ac-money-right-image" src="@/static/right_money.png"></image>
				</view>

        <button class="share-btn" @click="navgo" style="margin-top: 32rpx;"> 提 现 </button>
        <view class="ac-money-award-text"> <text class="ac-money-t-title-b">会员返佣奖励</text> </view>
				<view class="ac-right-bottom">
          <view class="vip-rules">
            <view class="rule-table">
              <view class="table-header">
                <text class="header-item">会员版本</text>
                <text class="header-item">时长</text>
                <text class="header-item">返现金额</text>
              </view>
              <view class="table-row" v-for="(rule, index) in vipRules" :key="index">
                <text class="row-item">{{rule.name}}</text>
                <text class="row-item">{{rule.duration}}</text>
                <text class="row-item reward">¥{{rule.reward}}</text>
              </view>
            </view>
          </view>
				</view>
		  </view>
      <view class="ac-common-top-image"> 
				<image mode="widthFix" class="ac-common-left" src="https://qaw.wwyxc.xyz/api/files/images/public/ac_left_award.png"></image>
			</view>
    </view>

    <!-- 邀请卡片 -->
    <view class="ac-ex-play">
			<view class="ac-ex-play-detail">
				<view class="ac-ex-play-step">
					<view class="ac-step-item">
						<view class="ac-ex-step-tip">step 1</view>
						<view class="ac-ex-step-image-content"><u-icon name="share" size="30" color="#fff"></u-icon></view>
						<view class="ac-ex-step-title">复制专属链接</view>
					</view>
					<view class="ac-step-item">
						<view class="ac-ex-step-tip">step 2</view>
						<view class="ac-ex-step-image-content"><u-icon name="share" size="30" color="#fff"></u-icon></view>
						<view class="ac-ex-step-title">将链接分享给好友</view>
					</view>
					<view class="ac-step-item">
						<view class="ac-ex-step-tip">step 3</view>
						<view class="ac-ex-step-image-content"><u-icon name="share" size="30" color="#fff"></u-icon></view>
						<view class="ac-ex-step-title">好友通过微信注册</view>
					</view>
				</view>
        <view class="invite-link">
          <view class="link-text">{{inviteLink}}</view>
          <view style="display: flex; align-items: center; justify-content: center;">
            <button class="share-btn" @click="copyLink" style="width: 240rpx;margin-right: 0;">复制</button>
            <button class="share-btn" @click="shareInvite" style="width: 240rpx"> 分享邀请 </button>
          </view>
        </view>
			</view>
			<view class="ac-common-top-image"> 
        <image mode="widthFix" class="ac-common-left" src="https://qaw.wwyxc.xyz/api/files/images/public/ac_left_play.png"></image>
      </view>
		</view>
    
    <!-- 返佣记录 -->
    <view class="record-section">
      <view class="section-header">
        <text class="section-title">返佣记录</text>
        <text class="view-all" @click="viewAllRecords">查看全部 ></text>
      </view>
      <view class="record-list">
        <view class="record-item" v-for="(item, index) in records" :key="index">
          <image class="avatar" :src="item.avatar || '/static/avatar-default.png'" mode="aspectFill"></image>
          <view class="info">
            <text class="name">{{item.name}}</text>
            <text class="vip-type">{{item.vipType}}会员</text>
          </view>
          <view class="reward-info">
            <text class="reward-amount">+¥{{item.reward}}</text>
            <text class="reward-time">{{item.time}}</text>
          </view>
        </view>
      </view>
      <view class="record-section-top-image"> 
        <image mode="widthFix" class="record-section-left" src="https://qaw.wwyxc.xyz/api/files/images/public/ac_left_my_invite.png"></image>
      </view>
    </view>
  </view>
</template>

<script>
export default {
  data() {
    return {
      userLevel: 3,
      totalEarnings: '568.50',
      withdrawable: '328.50',
      maxReward: 45,
      inviteLink: 'https://app.example.com/invite/abc123',
      vipRules: [
        {name: '月度VIP', duration: '1个月', reward: 15},
        {name: '季度VIP', duration: '3个月', reward: 30},
        {name: '年度VIP', duration: '12个月', reward: 45},
        {name: '终身VIP', duration: '永久', reward: 60}
      ],
      records: [
        {name: '张小明', vipType: '年度', time: '今天 14:30', reward: 45, avatar: ''},
        {name: '李华', vipType: '月度', time: '昨天 09:15', reward: 15, avatar: ''},
        {name: '王芳', vipType: '季度', time: '05-20 18:45', reward: 30, avatar: ''},
      ]
    }
  },
  methods: {
    handleWithdraw() {
      uni.showModal({
        title: '申请提现',
        content: `确定要提现¥${this.withdrawable}到您的账户吗？`,
        success: (res) => {
          if (res.confirm) {
            uni.showToast({
              title: '提现申请已提交',
              icon: 'success'
            });
            // 这里可以添加实际的提现逻辑
          }
        }
      });
    },
    copyLink() {
      uni.setClipboardData({
        data: this.inviteLink,
        success: () => {
          uni.showToast({
            title: '复制成功',
            icon: 'none'
          });
        }
      });
    },
    shareInvite() {
      uni.share({
        provider: 'weixin',
        scene: 'WXSceneSession',
        type: 0,
        href: this.inviteLink,
        title: '邀请你加入VIP会员，享专属优惠',
        summary: '通过我的链接注册，你我都能获得丰厚奖励',
        success: (res) => {
          console.log('分享成功', res);
        },
        fail: (err) => {
          console.log('分享失败', err);
        }
      });
    },
    navgo(){
      uni.navigateTo({
        url: '/subpages/mywallet/withdraw'
      });
    },

    viewAllRecords() {
      uni.navigateTo({
        url: '/subpages/mine/recommended/records'
      });
    }
  }
}
</script>

<style lang="scss" scoped>
.recommend-container {
  padding: 24rpx;
  background: linear-gradient(#45A3FD 0%, rgb(93, 104, 249) 17%, rgb(113, 120, 255) 66%, rgb(124, 130, 247) 100%);
  min-height: 100vh;
  padding-bottom: 100rpx;
}

.ac-ex-top-content {
  width: 100%;
  image {
    width: 100%;
  }
}

/* 会员返佣规则 */
.vip-rules {
  background: linear-gradient(167deg,#e8f2ff,#649cff);
  box-shadow: 2px 4px 6px 0 rgba(0,0,0,.12);
  border-radius: 24rpx;
  padding: 32rpx;
  margin-bottom: 24rpx;
  
  .section-header {
    margin-bottom: 24rpx;
    
    .section-title {
      font-size: 32rpx;
      font-weight: bold;
      color: #333;
    }
  }
  
  .rule-table {
    .table-header, .table-row {
      display: flex;
      padding: 20rpx 0;
    }
    
    .table-header {
      font-weight: bold;
    }
    
    .header-item, .row-item {
      flex: 1;
      text-align: center;
      font-size: 26rpx;
      color: #000;
    }
    
    .reward {
      color: red; 
      font-weight: bold;
    }
    
    .table-row:last-child {
      border-bottom: none;
    }
  }
}

/* 邀请卡片 */
.ac-ex-play {
    width: 100%;
    position: relative;
    margin: 80rpx auto auto;
}

.ac-ex-play-detail {
    width: 100%;
    // height: 265px;
    border-radius: 40rpx;
    background: linear-gradient(141.9deg,#fff,hsla(0,0%,100%,.52));
    padding: 48rpx 56rpx 0;
    box-sizing: border-box;
}

.ac-ex-play-right-top-tip {
    position: absolute;
    top: -30px;
    right: 0;
    color: #6c5ef3;
    font-size: 16px;
    display: flex;
    align-items: center
}

.ac-ex-play-tip-image {
    width: 20px;
    margin-right: 14px
}

.ac-common-left {
    width: 186px;
    position: absolute;
    top: -30px;
    left: 0
}

.ac-common-en {
    height: 32px;
    position: absolute;
    top: -32px;
    left: 192px
}

.ac-ex-play-step {
    // display: flex;
    // justify-content: space-between
}

.ac-step-item {
    width: 100%;
    display: flex;
    flex-direction: row;
    align-items: center;
    margin-top: 32rpx;
}

.ac-step-item:nth-child(3) {
    margin-right: 0
}

.ac-ex-step-tip {
    color: #171ea5;
    font-size: 28rpx;
    font-weight: 700
}

.ac-ex-step-image-content {
    width: 64rpx;
    height: 64rpx;
    background: linear-gradient(178.4deg,#d084ff,#8489ff);
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    box-sizing: border-box;
    margin: 0 32rpx;
}

.ac-ex-step-arrow {
    width: 30px
}

.ac-ex-step-title {
    color: #1d2283;
    font-size: 28rpx;
    text-align: center
}

.share-btn {
  background: linear-gradient(#45A3FD 0%, rgb(93, 104, 249) 17%, rgb(113, 120, 255) 66%, rgb(124, 130, 247) 100%);
  color: #fff;
  height: 88rpx;
  line-height: 88rpx;
  border-radius: 44rpx;
  font-size: 32rpx;
  font-weight: bold;
  display: flex;
  align-items: center;
  justify-content: center;
  
  &::after {
    border: none;
  }
  
  text {
    margin-left: 10rpx;
  }
}
/* 记录部分 */
.section-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 24rpx;
  
  .section-title {
    font-size: 32rpx;
    font-weight: bold;
    color: #5c78e9;
  }
  
  .view-all {
    font-size: 26rpx;
    color: #333;
  }
}

.record-section {
  border-radius: 40rpx;
  background: linear-gradient(141.9deg,#fff,hsla(0,0%,100%,.52));
  padding: 48rpx 56rpx 0;
  box-sizing: border-box;
  position: relative;
  margin-top: 80rpx;
  
  .record-list {
    .record-item {
      display: flex;
      align-items: center;
      padding: 24rpx 0;
      // border-bottom: 1rpx solid #4a6cf7;
      
      &:last-child {
        border-bottom: none;
      }
      
      .avatar {
        width: 80rpx;
        height: 80rpx;
        border-radius: 50%;
        margin-right: 20rpx;
        background-color: #7c93f3;
      }
      
      .info {
        flex: 1;
        
        .name {
          font-size: 28rpx;
          color: #333;
          display: block;
          margin-bottom: 8rpx;
        }
        
        .vip-type {
          font-size: 24rpx;
          color: #4a6cf7;
          background-color: rgba(74, 108, 247, 0.1);
          padding: 4rpx 12rpx;
          border-radius: 12rpx;
        }
      }
      
      .reward-info {
        text-align: right;
        
        .reward-amount {
          font-size: 28rpx;
          font-weight: bold;
          color: #ff6b00;
          display: block;
          margin-bottom: 8rpx;
        }
        
        .reward-time {
          font-size: 24rpx;
          color: #333;
        }
      }
    }
  }

  .record-section-top-image {
    position: absolute;
    left: 0;
    top: -30rpx;
    .record-section-left {
      width: 120px;
      top: -20px;
      left: -1px
    }
  }
}

// 收益卡片
.ac-ex-award {
    width: 100%;
    position: relative;
    margin: 80rpx auto auto;
}

.ac-ex-award-detail {
    width: 100%;
    border-radius: 40rpx;
    background: linear-gradient(141.9deg,#fff,hsla(0,0%,100%,.52));
    padding: 49rpx 36rpx;
    box-sizing: border-box;
}

.ac-money-t-title {
    color: #000;
    font-weight: 600;
    font-size: 20px;
    position: relative;
}

.ac-line-m {
    width: 1px;
    height: 14px;
    display: inline-block;
    background: #9aa5b8;
    margin: 0 16px;
}

.ac-money-t-title:after {
    content: "";
    display: inline-block;
    width: 100%;
    height: 10rpx;
    position: absolute;
    bottom: -6rpx;
    left: 0;
    background: red;
}

.ac-money-t-tip {
    color: #363132;
    font-size: 28rpx;
}

.ac-money-card {
    width: 100%;
    border-radius: 20px;
    margin-top: 16px;
    background: linear-gradient(110deg,#ffeffd 11.31%,#f0d4ff 99.03%);
    box-shadow: 2px 4px 6px 0 rgba(202,123,143,.30196078431372547);
    padding: 24px;
    box-sizing: border-box;
    position: relative;
    padding-bottom: 60rpx;
}

.ac-money-n-text {
    color: #000;
    font-size: 32rpx;
}

.ac-money-award-tip {
    padding: 12rpx 16rpx;
    width: 400rpx;
    margin-top: 12rpx;
    box-sizing: border-box;
    border-radius: 0 32rpx;
    background: linear-gradient(91deg,#d976fc 1.38%,#ff547d 99.48%);
}

.ac-money-right-image {
    position: absolute;
    width: 250rpx;
    right: 0;
    top: 0rpx;
}

.ac-m-a-tip-w {
  color: #fff;
  font-size: 28rpx;
  font-weight: 600
}

.ac-m-a-tip-y {
  color: #fff95d;
  font-size: 36rpx
}

.invite-link {
  margin: 32rpx 0;
  padding-bottom: 60rpx;
  .link-text {
    width: 100%;
    height: 60rpx;
    line-height: 60rpx;
    margin: 40rpx 0;
    text-align: center;
    color: #fff;
    background-color: #45A3FD;
    border-radius: 8rpx;
  }
}

.ac-common-top-image {
  position: absolute;
  left: 0;
  top: 0;
  .ac-common-left {
    width: 120px;
    top: -20px;
    left: -1px
  }
}

.ac-money-award-text {
    margin-top: 32px
}

.ac-money-t-title-b {
    color: #000;
    font-size: 40rpx;
    font-weight: 600;
    position: relative
}

.ac-money-t-title-b:after {
    content: "";
    display: inline-block;
    width: 100%;
    height: 10rpx;
    position: absolute;
    bottom: -6px;
    left: 0;
    background: #00f;
}

.ac-right-bottom {
    margin-top: 16px
}

.xhz_bg {
    background: linear-gradient(165.9deg,#fff,#babefd)
}

</style>