
<template>
	<view>
    <view class="time-picker-mask" v-if="BreakTimePicker" @click="closeBreakTimePicker"></view>
		<view class="time-picker-popup" v-if="BreakTimePicker">
            <view class="picker-header">
                <text class="picker-title">VIP</text>
                <image class="close-icon picker-header-icon" src="/static/del.png" @click="closeBreakTimePicker"></image>
            </view>
            <view class="picker-content">
                <view class="picker-content-title">客户直接平台联系您，询单推款超快速</view>
                <view class="picker-content-item">
                    <view class="picker-content-item-title">开通会员，即可使用在线聊天</view>
                    <view class="picker-content-item-desc"></view>
                </view>
                <view class="picker-content-image">
                    <image  src="/static/mine/vip_chat.png" @click="closeBreakTimePicker"></image>
                </view>
            </view>
            <view class="picker-content-button">
                <view class="picker-content-button-item picker-content-button-left" @click="getOpen">会员详情</view>
                <view class="picker-content-button-item picker-content-button-right" @click="getOpen">去开通</view>
            </view>
         </view>
    </view>
	</view>
</template>

<script>
// import { image } from '../../utils/http';

	export default {
		data() {
			return {
				  BreakTimePicker:false,
			};
		},
        onLoad() {
		},
		methods: {
            getconfig(){
                this.BreakTimePicker=true
            },closeBreakTimePicker(){
                this.BreakTimePicker=false
            },getOpen(){
                uni.navigateTo({
                    url: '/subpages/mine/vipmember/vipmember'
                })
            }
		},
	}
</script>

<style lang="scss" scoped>

/* 时间选择弹窗样式 */
.time-picker-mask {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: rgba(0, 0, 0, 0.5);
  z-index: 999;
}

.time-picker-popup {
  position: fixed;
  bottom: 0;
  left: 0;
  width: 100%;
  background-color: #fff;
  border-radius: 16rpx;
  z-index: 1000;
  background: linear-gradient(#e4bf9a 0%, white 50%);
}

.picker-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 20rpx;
      position: relative;
}

.picker-header-icon{
    position: absolute;

}



.close-icon{
  width: 36rpx;
  height: 36rpx;
}


.picker-title{
    text-align: center;
    font-size: 38rpx;
    font-weight: bold;
    color: #333;
    width: 100%;

}

.picker-content-title{
    font-size: 38rpx;
    font-weight: bold;
    color: #4f3717;
    text-align: center;
    margin-top: 40rpx;
}


.picker-content-item{
    position: relative;
}

.picker-content-item-title{
    font-size: 32rpx;
    color: #4f3717;
    text-align: center;
    margin-top: 20rpx;
}

.picker-content-item-desc{
    position: absolute;
    top: 50%;
    transform: translateY(-50%);
    font-size: 32rpx;
    font-weight: 600;
    color: #333;
    width: 100%;
}

.picker-content-image{
    margin: auto;
    margin-top: 50rpx;
    width: 80%;
}

.picker-content-button{
    display: flex;
    margin-bottom: 20rpx;
    width: 90%;
    margin: auto;
    margin-top: 50rpx;
    padding: 20rpx 0rpx;
}
.picker-content-button-left{
    width: 40%;
    font-size: 38rpx;
    line-height: 100rpx;
    text-align: center;
}
.picker-content-button-right{
    width: 60%;
    font-size: 38rpx;
    line-height: 100rpx;
    text-align: center;
    border-radius: 50rpx;
    color: #fff;
    background: linear-gradient(to right, #fa6a2b 0%, #f54e3c 100%);
}

</style>