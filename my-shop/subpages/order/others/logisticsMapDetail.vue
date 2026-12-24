<template>
  <view class="logistics-map-detail">
<!--    TODO 地图api-->
    <!-- 物流卡片 -->
    <view class="logistics-card">
      <view class="logistics-status-row">
        <image :src="logistics.companyIcon" class="company-icon" />
        <text class="company-name">{{ logistics.company }}</text>
        <text class="logistics-no">{{ logistics.number }}</text>
        <text class="call-phone" @click="callPhone">打电话</text>
      </view>
      <view class="logistics-address">
        <view class="address-label-circle">收</view>
        <text class="address-label">[收货地址]</text>
        <view class="address-row">{{ address }}</view>
      </view>
      <view class="logistics-progress" v-if="logistics.timeline && logistics.timeline.length > 0">
        <template v-if="showAllLogistics">
          <view v-for="(item, idx) in logistics.timeline" :key="idx" class="progress-item" :class="{active: idx === 0}">
            <view class="progress-dot"></view>
            <view class="progress-content">
              <view class="progress-status-row">
                <text class="progress-status">{{ item.status }}</text>
              </view>
              <view v-if="item.time" class="progress-time-row">
                <text class="progress-time">{{ item.time }}</text>
              </view>
              <view v-if="item.desc" class="progress-desc-wrap">
                <view class="progress-desc-block">
                  <text v-html="formatDescWithPhoneWrap(item.desc)"></text>
                </view>
              </view>
            </view>
          </view>
        </template>
        <template v-else>
          <view v-for="(item, idx) in logistics.timeline.slice(0, 1)" :key="idx" class="progress-item" :class="{active: idx === 0}">
            <view class="progress-dot"></view>
            <view class="progress-content">
              <view class="progress-status-row">
                <text class="progress-status">{{ item.status }}</text>
              </view>
              <view v-if="item.time" class="progress-time-row">
                <text class="progress-time">{{ item.time }}</text>
              </view>
              <view v-if="item.desc" class="progress-desc-wrap">
                <view class="progress-desc-block">
                  <text v-html="formatDescWithPhoneWrap(item.desc)"></text>
                </view>
              </view>
            </view>
          </view>
        </template>
      </view>
      <view class="logistics-progress" v-else>
        <view class="progress-item">
          <view class="progress-dot"></view>
          <view class="progress-content">
            <view class="progress-status">暂无物流信息</view>
          </view>
        </view>
      </view>
      <view class="logistics-toggle logistics-toggle-center" @click="toggleLogistics" v-if="logistics.timeline && logistics.timeline.length > 1">
        <text class="logistics-toggle-text">{{ showAllLogistics ? '收起' : '展开' }}</text>
        <text class="logistics-toggle-arrow">{{ showAllLogistics ? '∧' : '∨' }}</text>
      </view>
    </view>

    <!-- 广告位 -->
    <view class="ad-banner">
<!--      <image src="/static/ac_top_title_image.png" class="ad-img" mode="widthFix" />-->
      <image src="https://qaw.wwyxc.xyz/api/files/images/public/ac_top_title_image.png" class="ad-img" mode="widthFix"></image>
    </view>
  </view>
</template>

<script>
import { queryLogistics } from '@/api/logistics.js'

export default {
  data() {
    return {
      orderNo: '',
      logistics: {
        company: '',
        companyIcon: '/static/kuaidi.png',
        number: '',
        timeline: [],
      },
      address: '',
      showAllLogistics: false,
    }
  },
  onLoad(options) {
    if (options.orderNo) {
      this.orderNo = options.orderNo
      this.fetchLogisticsData()
      this.fetchOrderDetail()
    }
  },
  methods: {
    // 获取订单详情（收货地址、物流公司、单号）
    async fetchOrderDetail() {
      try {
        const res = await this.$get('/order/detail', { orderNo: this.orderNo })
        if (res.code === 200 && res.data) {
          const data = res.data
          // 收货地址
          this.address = (data.receiverName || '') + ' ' + (data.receiverPhone || '') + ' ' +
            (data.receiverProvince || '') + (data.receiverCity || '') + (data.receiverDistrict || '') + (data.receiverAddress || '')

          // 物流信息
          if (data.logisticsCompany) {
            this.logistics.company = data.logisticsCompany
          }
          if (data.trackingNo) {
            this.logistics.number = data.trackingNo
          }
        }
      } catch (err) {
        console.error('获取订单详情失败:', err)
      }
    },

    // 获取物流信息
    async fetchLogisticsData() {
      uni.showLoading({ title: '加载中...' })
      try {
        const res = await queryLogistics(this.orderNo)
        uni.hideLoading()
        if (res.code === 200 && res.data) {
          this.parseLogisticsData(res.data)
        }
      } catch (err) {
        uni.hideLoading()
        console.error('获取物流信息失败:', err)
      }
    },

    // 解析物流数据
    parseLogisticsData(data) {
      // 后端返回格式: { waybillId, deliveryName, deliveryId, status }
      if (data.deliveryName) {
        this.logistics.company = data.deliveryName
      }
      if (data.waybillId) {
        this.logistics.number = data.waybillId
      }
      this.logistics.companyIcon = this.getCompanyIcon(data.deliveryId)

      // 显示基本状态
      const statusText = this.getStatusText(data.status)
      if (statusText) {
        this.logistics.timeline = [{
          status: statusText,
          time: '',
          desc: ''
        }]
      }
    },

    getStatusText(status) {
      // 微信物流API运单状态
      const statusMap = {
        0: '待揽收',
        1: '已揽件',
        2: '运输中',
        3: '派件中',
        4: '已签收',
        5: '异常',
        6: '代签收'
      }
      return statusMap[status] || '运输中'
    },

    getCompanyIcon(code) {
      const iconMap = {
        'SF': '/static/sf.png',
        'ZTO': '/static/zto.png',
        'YTO': '/static/yto.png',
        'STO': '/static/sto.png',
        'YD': '/static/yunda.png',
        'JTSD': '/static/jitu.png',
        'EMS': '/static/ems.png',
        'JD': '/static/jd.png'
      }
      return iconMap[code] || '/static/kuaidi.png'
    },

    callPhone() {
      // 取第一个物流节点desc中的电话
      if (this.logistics.timeline && this.logistics.timeline.length > 0) {
        const desc = this.logistics.timeline[0].desc || ''
        const match = desc.match(/(1[3-9]\d{9})/)
        if (match) {
          uni.makePhoneCall({ phoneNumber: match[1] })
          return
        }
      }
      uni.showToast({ title: '未找到电话', icon: 'none' })
    },
    formatDescWithPhoneWrap(desc) {
      if (!desc) return ''
      const phoneReg = /(1[3-9]\d{9})/g
      let lastIndex = 0
      let result = ''
      let match
      let parts = []
      while ((match = phoneReg.exec(desc)) !== null) {
        parts.push({
          text: desc.slice(lastIndex, match.index),
          phone: false
        })
        parts.push({
          text: match[1],
          phone: true
        })
        lastIndex = match.index + match[1].length
      }
      if (lastIndex < desc.length) {
        parts.push({ text: desc.slice(lastIndex), phone: false })
      }
      result = parts.map(p => p.phone
          ? `<span class='desc-phone' style='color:#007aff;white-space:nowrap;'>${p.text}</span>`
          : `<span style='word-break:break-all;'>${p.text}</span>`
      ).join('')
      return result
    },
    toggleLogistics() {
      this.showAllLogistics = !this.showAllLogistics
    }
  }
}
</script>

<style lang="scss" scoped>
.logistics-map-detail {
  background: #f7f7f7;
  min-height: 100vh;
}
.logistics-card {
  background: #fff;
  border-radius: 16rpx;
  margin: 24rpx;
  padding: 24rpx;
  box-shadow: 0 2rpx 8rpx rgba(0,0,0,0.04);
}
.logistics-status-row {
  display: flex;
  align-items: center;
  margin-bottom: 12rpx;
  position: relative;
}
.company-icon {
  width: 36rpx;
  height: 36rpx;
  border-radius: 50%;
  background: #f5f5f5;
}
.company-name {
  font-size: 28rpx;
  font-weight: bold;
  color: #333;
}
.logistics-no {
  font-size: 24rpx;
  color: #888;
  margin-left: 12rpx;
}
.call-btn {
  margin-left: auto;
  font-size: 24rpx;
  color: #007aff;
  background: none;
  border: none;
}
.logistics-address {
  font-size: 24rpx;
  color: #666;
  margin-bottom: 18rpx;
}
.address-label {
  color: #888;
  margin-right: 8rpx;
}
.logistics-progress {
  border-left: 3rpx solid #f0f0f0;
  padding-left: 24rpx;
}
.progress-item {
  display: flex;
  align-items: flex-start;
  margin-bottom: 24rpx;
  position: relative;
}
.progress-dot {
  width: 16rpx;
  height: 16rpx;
  border-radius: 50%;
  background: #bbb;
  position: absolute;
  left: -32rpx;
  top: 4rpx;
}
.progress-item.active .progress-dot {
  background: #4caf50;
  width: 20rpx;
  height: 20rpx;
  left: -34rpx;
  top: 2rpx;
}
.progress-content {
  margin-left: 12rpx;
  flex: 1;
}
.progress-status-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 2rpx;
}
.progress-status {
  font-size: 26rpx;
  color: #222;
  font-weight: 500;
}
.progress-item.active .progress-status {
  color: #4caf50;
  font-weight: bold;
}
.progress-time {
  font-size: 22rpx;
  color: #888;
  margin-left: 12rpx;
}
.progress-desc {
  font-size: 22rpx;
  color: #888;
  margin-top: 2rpx;
}
.ad-banner {
  width: 100%;
  padding: 5px;
  display: flex;
  justify-content: center;
  margin-top: 1px;
  background: transparent;
  margin-bottom: 24px;
}
.ad-img {
  width: 95vw;
  height: 60px;
  border-radius: 30px / 50%;
  box-shadow: 0 2px 8px rgba(0,0,0,0.04);
  margin: 10px 0;
  object-fit: cover;
}
.call-phone {
  color: #999;
  font-size: 26rpx;
  cursor: pointer;
  background: none;
  border: none;
  padding: 0;
  position: absolute;
  right: 0;
  top: 50%;
  transform: translateY(-50%);
  display: flex;
  align-items: center;
  justify-content: flex-end;
}
.logistics-no {
  margin-left: 12rpx;
  color: #888;
  font-size: 24rpx;
}
.logistics-address {
  color: #888;
  font-size: 22rpx;
  margin-bottom: 18rpx;
}
.address-row {
  color: #888;
  font-size: 22rpx;
  line-height: 1.6;
}
.desc-phone {
  color: #007aff !important;
  cursor: pointer;
  text-decoration: underline;
  white-space: nowrap;
}
.address-label-circle {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32rpx;
  height: 32rpx;
  border-radius: 50%;
  background: #bbb;
  color: #fff;
  font-size: 20rpx;
  margin-right: 10rpx;
  font-weight: bold;
}
.progress-time-row {
  margin-bottom: 2rpx;
}
.progress-desc-wrap {
  width: 100%;
  display: flex;
  flex-direction: column;
}
.progress-desc-block {
  width: 100%;
  word-break: break-all;
  white-space: pre-line;
}
.logistics-toggle {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  cursor: pointer;
  margin: 8rpx 0 0 0;
  user-select: none;
}
.logistics-toggle-text {
  color: #888;
  font-size: 24rpx;
  margin-right: 4rpx;
}
.logistics-toggle-arrow {
  color: #888;
  font-size: 26rpx;
}
.logistics-toggle-center {
  justify-content: center !important;
  margin-top: 12rpx;
}
</style>
