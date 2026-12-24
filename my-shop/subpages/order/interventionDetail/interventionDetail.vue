<template>
  <view class="intervention-detail-page">
    <view class="page-content">
      <!-- 介入状态卡片 -->
      <view class="status-card" :class="'status-' + interventionInfo.status">
        <view class="status-header">
          <u-icon :name="statusIcon" size="40" color="#fff"></u-icon>
          <text class="status-text">{{statusText}}</text>
        </view>
        <view class="status-desc" v-if="statusDesc">
          <text>{{statusDesc}}</text>
        </view>
        <view class="status-estimate" v-if="showEstimate">
          <u-icon name="clock" size="16" color="#fff"></u-icon>
          <text>预计3个工作日内处理完成</text>
        </view>
      </view>

      <!-- 平台受理提示 -->
      <view class="platform-notice" v-if="interventionInfo.status === 1 || interventionInfo.status === 2">
        <u-icon name="info-circle" size="18" color="#409eff"></u-icon>
        <text class="notice-text">平台已介入处理，请买家和卖家补充证据，客服将根据证据判决</text>
      </view>

      <!-- 平台要求补充材料时，同步展示证据补充入口 -->
      <view class="supplement-banner" v-if="needSupplement" @click="handleAction('supplementEvidence')">
        <view class="supplement-banner-main">
          <u-icon name="info-circle-fill" size="20" color="#ff6700"></u-icon>
          <view class="supplement-banner-text">
            <text class="supplement-title">平台要求您补充证据材料</text>
            <text class="supplement-desc">请尽快上传相关凭证，便于客服尽快判决</text>
          </view>
        </view>
        <view class="supplement-banner-btn">去补充</view>
      </view>

      <!-- 判决结果 (已判决状态显示，在处理进度上方) -->
      <view class="judgment-section" v-if="showJudgment">
        <view class="section-title">判决结果</view>
        <view class="judgment-card" :class="'result-' + interventionInfo.judgmentResult">
          <view class="judgment-header">
            <u-icon :name="judgmentIcon" size="24" :color="judgmentColor"></u-icon>
            <text class="judgment-text">{{judgmentText}}</text>
          </view>
          <view class="judgment-refund" v-if="interventionInfo.judgmentResult === 3 && interventionInfo.compensationAmount">
            <text class="refund-label">退款金额：</text>
            <text class="refund-amount">¥{{Number(interventionInfo.compensationAmount).toFixed(2)}}</text>
          </view>
          <view class="judgment-time">
            <text>判决时间：{{formatTime(interventionInfo.judgmentTime)}}</text>
          </view>
        </view>
      </view>

      <!-- 处理进度 -->
      <view class="progress-section">
        <view class="section-title">处理进度</view>
        <view class="progress-list">
          <view
            class="progress-item"
            v-for="(item, index) in progressList"
            :key="index"
            :class="{active: item.active, latest: index === progressList.length - 1}"
          >
            <view class="progress-dot"></view>
            <view class="progress-line" v-if="index < progressList.length - 1"></view>
            <view class="progress-content">
              <text class="progress-text">{{item.text}}</text>
              <text class="progress-desc" v-if="item.desc">{{item.desc}}</text>
              <text class="progress-time" v-if="item.time">{{formatTime(item.time)}}</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 介入信息 -->
      <view class="info-section">
        <view class="section-title">介入信息</view>
        <view class="info-list">
          <view class="info-item">
            <text class="info-label">介入编号</text>
            <view class="info-value">
              <text>{{interventionNo}}</text>
              <text class="copy-btn" @click="copyInterventionNo">复制</text>
            </view>
          </view>
          <view class="info-item">
            <text class="info-label">订单编号</text>
            <view class="info-value">
              <text>{{interventionInfo.orderNo}}</text>
              <text class="copy-btn" @click="copyOrderNo">复制</text>
            </view>
          </view>
          <view class="info-item">
            <text class="info-label">申请人</text>
            <text class="info-value">{{applicantTypeText}}</text>
          </view>
          <view class="info-item">
            <text class="info-label">介入原因</text>
            <text class="info-value">{{interventionInfo.reasonType}}</text>
          </view>
          <view class="info-item info-item-block" v-if="interventionInfo.reasonDesc">
            <text class="info-label">详细说明</text>
            <view class="info-desc-content">
              <text>{{interventionInfo.reasonDesc}}</text>
            </view>
          </view>
          <view class="info-item">
            <text class="info-label">申请时间</text>
            <text class="info-value">{{formatTime(interventionInfo.createTime)}}</text>
          </view>
          <view class="info-item" v-if="interventionInfo.acceptTime">
            <text class="info-label">受理时间</text>
            <text class="info-value">{{formatTime(interventionInfo.acceptTime)}}</text>
          </view>
          <view class="info-item" v-if="interventionInfo.judgmentTime">
            <text class="info-label">判决时间</text>
            <text class="info-value">{{formatTime(interventionInfo.judgmentTime)}}</text>
          </view>
        </view>
      </view>

      <!-- 证据材料（按时间正序，买家卖家混合展示） -->
      <view class="evidence-section" v-if="allEvidenceList.length > 0">
        <view class="section-title">证据材料</view>
        <view
          class="evidence-item"
          v-for="(item, idx) in allEvidenceList"
          :key="idx"
        >
          <view class="evidence-header">
            <text class="evidence-role" :class="'role-' + item.role">{{item.roleText}}</text>
            <text class="evidence-time" v-if="item.time">{{formatTime(item.time)}}</text>
          </view>
          <view class="image-grid" v-if="item.images && item.images.length > 0">
            <image
              v-for="(image, imgIdx) in item.images"
              :key="imgIdx"
              class="evidence-image"
              :src="image"
              mode="aspectFill"
              @click="previewEvidenceImage(idx, imgIdx)"
            ></image>
          </view>
          <view class="evidence-desc" v-if="item.desc">
            <text class="desc-label">证据说明：</text>
            <text class="desc-text">{{item.desc}}</text>
          </view>
        </view>
      </view>

      <!-- 相关订单 -->
      <view class="info-section">
        <view class="section-title">相关订单</view>
        <view class="order-card" @click="goToOrderDetail">
          <view class="order-header">
            <text class="order-no">订单号：{{interventionInfo.orderNo}}</text>
            <u-icon name="arrow-right" size="16" color="#999"></u-icon>
          </view>
          <view class="product-row">
            <image
              class="product-image"
              :src="interventionInfo.productImage"
              mode="aspectFill"
            ></image>
            <view class="product-detail">
              <text class="product-name">{{interventionInfo.productName}}</text>
              <text class="product-spec">{{interventionInfo.spec || '默认规格'}}</text>
              <view class="product-price-row">
                <text class="product-price">¥{{interventionInfo.productPrice}}</text>
                <text class="product-count">x{{interventionInfo.productCount}}</text>
              </view>
            </view>
          </view>
        </view>
      </view>
    </view>

    <!-- 底部操作栏 -->
    <view class="footer-toolbar" v-if="actionButtons.length > 0">
      <view class="button-group">
        <button
          v-for="(btn, index) in actionButtons"
          :key="index"
          class="action-btn"
          :class="'btn-' + btn.type"
          @click="handleAction(btn.action)"
        >
          {{btn.text}}
        </button>
      </view>
      <view class="safe-area-inset-bottom"></view>
    </view>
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
  </view>
</template>

<script>
import { imageUtil } from '@/utils/imageUtil.js';
import contactMixin from '@/mixins/contactMixin.js';

export default {
  mixins: [contactMixin],
  data() {
    return {
      interventionNo: '',
      interventionInfo: {
        orderNo: '',
        status: 0,
        applicantType: 1,
        reasonType: '',
        reasonDesc: '',
        evidenceDesc: '',
        createTime: '',
        acceptTime: '',
        judgmentResult: null,
        compensationAmount: null,
        judgmentDesc: '',
        judgmentTime: '',
        result: '',
        updateTime: '',
        productImage: '',
        productName: '',
        spec: '',
        productPrice: 0,
        productCount: 1
      },
      evidenceImages: [],
      replyList: [],       // 平台回复记录
      evidenceList: [],    // 补充证据记录
      currentUserRole: 0   // 当前用户角色: 1-买家, 2-卖家
    };
  },
  computed: {
    statusConfig() {
      const configs = {
        0: { text: '待受理', icon: 'clock', desc: '平台正在处理您的申请' },
        1: { text: '受理中', icon: 'reload', desc: '平台客服正在调查核实' },
        2: { text: '判决中', icon: 'hourglass', desc: '平台正在做出判决' },
        3: { text: '已判决', icon: 'checkmark-circle', desc: '判决已完成' },
        4: { text: '已关闭', icon: 'close-circle', desc: '介入已关闭' }
      };
      let config = configs[this.interventionInfo.status] || configs[0];
      // 区分申请人撤销和管理员关闭
      if (this.interventionInfo.status === 4) {
        const result = this.interventionInfo.result || '';
        if (result.includes('主动撤销')) {
          config = { text: '已撤销', icon: 'close-circle', desc: '您已主动撤销介入申请' };
        }
      }
      return config;
    },
    statusIcon() {
      return this.statusConfig.icon;
    },
    statusText() {
      return this.statusConfig.text;
    },
    statusDesc() {
      return this.statusConfig.desc;
    },
    showEstimate() {
      return [0, 1, 2].includes(this.interventionInfo.status);
    },
    applicantTypeText() {
      return this.interventionInfo.applicantType === 1 ? '买家' : '卖家';
    },
    showJudgment() {
      return this.interventionInfo.status === 3 && this.interventionInfo.judgmentResult;
    },
    judgmentConfig() {
      const configs = {
        1: { text: '支持买家', icon: 'checkmark-circle-fill', color: '#43b581' },
        2: { text: '支持卖家', icon: 'checkmark-circle-fill', color: '#1989fa' },
        3: { text: '各退一步', icon: 'info-circle-fill', color: '#ff9500' },
        4: { text: '支持买家(退货退款)', icon: 'checkmark-circle-fill', color: '#43b581' }
      };
      return configs[this.interventionInfo.judgmentResult] || configs[1];
    },
    judgmentIcon() {
      return this.judgmentConfig.icon;
    },
    judgmentColor() {
      return this.judgmentConfig.color;
    },
    judgmentText() {
      return this.judgmentConfig.text;
    },
    // 所有证据材料（按时间正序，买家卖家混合排列）
    allEvidenceList() {
      const list = [];
      // 1. 初始申请时的证据
      if (this.interventionInfo.applicantType && (this.evidenceImages.length > 0 || this.interventionInfo.evidenceDesc)) {
        const role = this.interventionInfo.applicantType === 1 ? 'buyer' : 'seller';
        list.push({
          role,
          roleText: role === 'buyer' ? '买家' : '卖家',
          images: this.evidenceImages.map(img => imageUtil.getImageUrl(img)),
          desc: this.interventionInfo.evidenceDesc || '',
          time: this.interventionInfo.createTime || ''
        });
      }
      // 2. 补充证据
      if (this.evidenceList && this.evidenceList.length > 0) {
        this.evidenceList.forEach(e => {
          let images = [];
          if (e.images) {
            try { images = JSON.parse(e.images).map(img => imageUtil.getImageUrl(img)); } catch (err) {}
          }
          if (images.length > 0 || e.description) {
            list.push({
              role: e.submitterType === 1 ? 'buyer' : e.submitterType === 2 ? 'seller' : 'platform',
              roleText: e.submitterType === 1 ? '买家' : e.submitterType === 2 ? '卖家' : '平台',
              images,
              desc: e.description || '',
              time: e.createTime || ''
            });
          }
        });
      }
      // 按时间正序排列
      list.sort((a, b) => {
        if (!a.time) return -1;
        if (!b.time) return 1;
        return new Date(a.time) - new Date(b.time);
      });
      return list;
    },
    // 是否需要当前用户补充材料（根据平台回复判断）
    needSupplement() {
      if (!this.replyList || this.replyList.length === 0) return false;
      if (![0, 1, 2].includes(this.interventionInfo.status)) return false;
      // 找最新的一条要求补充材料的回复
      const supplementReplies = this.replyList.filter(r => r.replyType === 2 || r.replyType === 3);
      if (supplementReplies.length === 0) return false;
      const latestReply = supplementReplies[supplementReplies.length - 1];
      // replyType=2 要求买家补充 → 买家看到按钮
      // replyType=3 要求卖家补充 → 卖家看到按钮
      if (latestReply.replyType === 2 && this.currentUserRole === 1) return true;
      if (latestReply.replyType === 3 && this.currentUserRole === 2) return true;
      return false;
    },
    // 完整处理进度时间线 - 按时间正序排列
    progressList() {
      const events = [];
      const info = this.interventionInfo;
      const applicant = info.applicantType === 1 ? '买家' : '卖家';

      // 1. 提交介入申请（始终显示）
      events.push({
        text: '提交介入申请',
        desc: info.reasonType ? `${applicant}发起，原因：${info.reasonType}` : `${applicant}发起介入申请`,
        time: info.createTime,
        role: info.applicantType === 1 ? 'buyer' : 'seller'
      });

      // 2. 平台受理
      if (info.status >= 1 && info.acceptTime) {
        events.push({
          text: '平台已受理',
          desc: '平台客服已介入调查',
          time: info.acceptTime,
          role: 'platform'
        });
      }

      // 3. 平台回复记录
      if (this.replyList && this.replyList.length > 0) {
        this.replyList.forEach(reply => {
          let text = '平台回复';
          let desc = reply.content || '';
          if (reply.replyType === 2) {
            text = '平台要求买家补充材料';
          } else if (reply.replyType === 3) {
            text = '平台要求卖家补充材料';
          }
          events.push({
            text: text,
            desc: desc,
            time: reply.createTime,
            role: 'platform'
          });
        });
      }

      // 4. 补充证据记录
      if (this.evidenceList && this.evidenceList.length > 0) {
        this.evidenceList.forEach(evidence => {
          const who = evidence.submitterType === 1 ? '买家' : evidence.submitterType === 2 ? '卖家' : '平台';
          events.push({
            text: `${who}补充了证据材料`,
            desc: evidence.description || '',
            time: evidence.createTime,
            role: evidence.submitterType === 1 ? 'buyer' : evidence.submitterType === 2 ? 'seller' : 'platform'
          });
        });
      }

      // 5. 已判决
      if (info.status === 3 && info.judgmentTime) {
        const resultMap = { 1: '支持买家', 2: '支持卖家', 3: '各退一步' };
        let resultText = resultMap[info.judgmentResult] || '';
        if (info.judgmentResult === 3 && info.compensationAmount) {
          resultText += '，退款金额：¥' + Number(info.compensationAmount).toFixed(2);
        }
        events.push({
          text: '平台已做出判决',
          desc: resultText + (info.result ? '：' + info.result : ''),
          time: info.judgmentTime,
          role: 'platform'
        });
      }

      // 6. 已关闭
      if (info.status === 4) {
        const result = info.result || '';
        events.push({
          text: result.includes('主动撤销') ? '申请人撤销介入' : '介入已关闭',
          desc: result,
          time: info.updateTime || '',
          role: result.includes('主动撤销') ? 'buyer' : 'platform'
        });
      }

      // 按时间正序排列
      events.sort((a, b) => {
        if (!a.time && !b.time) return 0;
        if (!a.time) return 1;
        if (!b.time) return -1;
        const ta = new Date(String(a.time).replace(/T/g, ' ').replace(/-/g, '/'));
        const tb = new Date(String(b.time).replace(/T/g, ' ').replace(/-/g, '/'));
        return ta - tb;
      });

      // 标记所有为 active
      events.forEach(item => {
        item.active = true;
      });

      return events;
    },
    // 操作按钮
    actionButtons() {
      const buttons = [];
      buttons.push({ text: '查看订单', type: 'default', action: 'viewOrder' });
      if ([0, 1].includes(this.interventionInfo.status)) {
        // 申请人可以撤销介入
        if (this.isApplicant) {
          buttons.push({ text: '撤销介入', type: 'warning', action: 'cancelIntervention' });
        }
        buttons.push({ text: '补充凭证', type: 'default', action: 'supplementEvidence' });
        buttons.push({ text: '联系客服', type: 'primary', action: 'contactService' });
      } else if (this.interventionInfo.status === 2) {
        buttons.push({ text: '补充凭证', type: 'default', action: 'supplementEvidence' });
        buttons.push({ text: '联系客服', type: 'primary', action: 'contactService' });
      }
      return buttons;
    },
    // 当前用户是否为介入申请人
    isApplicant() {
      return this.currentUserRole > 0 &&
             this.currentUserRole === this.interventionInfo.applicantType;
    }
  },
  onLoad(options) {
    if (options.interventionNo) {
      this.interventionNo = options.interventionNo;
      this.loadInterventionDetail();
    } else if (options.orderNo) {
      this.loadInterventionByOrderNo(options.orderNo);
    }
  },
  methods: {
    // 格式化时间
    formatTime(dateStr) {
      if (!dateStr) return '';
      try {
        const normalized = String(dateStr).replace('T', ' ').replace(/-/g, '/');
        const date = new Date(normalized);
        if (isNaN(date.getTime())) return dateStr;
        const Y = date.getFullYear();
        const M = String(date.getMonth() + 1).padStart(2, '0');
        const D = String(date.getDate()).padStart(2, '0');
        const h = String(date.getHours()).padStart(2, '0');
        const m = String(date.getMinutes()).padStart(2, '0');
        const s = String(date.getSeconds()).padStart(2, '0');
        return `${Y}-${M}-${D} ${h}:${m}:${s}`;
      } catch (e) {
        return dateStr;
      }
    },

    // 加载介入详情
    async loadInterventionDetail() {
      try {
        uni.showLoading({ title: '加载中...' });

        const res = await this.$get(`/order/intervention/detail/${this.interventionNo}`);

        if (res.code === 200 && res.data) {
          this.parseInterventionData(res.data);
        } else {
          throw new Error(res.message || '获取介入详情失败');
        }

        uni.hideLoading();
      } catch (error) {
        uni.hideLoading();
        console.error('加载介入详情失败:', error);
        uni.showToast({ title: error.message || '加载失败', icon: 'none' });
      }
    },

    // 通过订单号加载
    async loadInterventionByOrderNo(orderNo) {
      try {
        uni.showLoading({ title: '加载中...' });

        const res = await this.$get(`/order/intervention/by-order/${orderNo}`);

        if (res.code === 200 && res.data) {
          this.interventionNo = res.data.interventionNo;
          this.parseInterventionData(res.data);
        } else {
          throw new Error(res.message || '查询介入记录失败');
        }

        uni.hideLoading();
      } catch (error) {
        uni.hideLoading();
        console.error('查询介入记录失败:', error);
        uni.showToast({ title: error.message || '查询失败', icon: 'none' });
      }
    },

    // 解析介入数据（统一处理）
    parseInterventionData(data) {
      this.interventionInfo = {
        orderNo: data.orderNo || '',
        status: data.status !== undefined ? data.status : 0,
        applicantType: data.applicantType || 1,
        reasonType: data.interventionType || data.reasonType || '',
        reasonDesc: data.reason || data.reasonDesc || '',
        evidenceDesc: data.evidenceDesc || '',
        createTime: data.createTime || '',
        acceptTime: data.acceptTime || '',
        updateTime: data.updateTime || '',
        judgmentResult: data.judgmentResult,
        compensationAmount: data.compensationAmount,
        judgmentDesc: data.result || data.judgmentDesc || '',
        judgmentTime: data.judgmentTime || '',
        result: data.result || '',
        productImage: '/static/logo.jpg',
        productName: '商品',
        spec: '',
        productPrice: 0,
        productCount: 1
      };

      // 解析证据图片
      if (data.evidenceImages) {
        try {
          this.evidenceImages = JSON.parse(data.evidenceImages);
        } catch (e) {
          this.evidenceImages = [];
        }
      } else {
        this.evidenceImages = [];
      }

      // 并行加载商品信息、回复记录、补充证据
      if (data.orderNo) {
        this.loadOrderProductInfo(data.orderNo);
      }
      this.loadReplyList();
      this.loadEvidenceList();
    },

    // 加载平台回复记录
    async loadReplyList() {
      if (!this.interventionNo) return;
      try {
        const res = await this.$get(`/order/intervention/reply/list/${this.interventionNo}`);
        if (res.code === 200 && res.data) {
          this.replyList = res.data;
        }
      } catch (e) {
        // 接口可能不存在，静默处理
        console.warn('加载回复记录失败:', e);
        this.replyList = [];
      }
    },

    // 加载补充证据列表
    async loadEvidenceList() {
      if (!this.interventionNo) return;
      try {
        const res = await this.$get(`/order/intervention/evidence/list/${this.interventionNo}`);
        if (res.code === 200 && res.data) {
          this.evidenceList = res.data;
        }
      } catch (e) {
        console.warn('加载补充证据失败:', e);
        this.evidenceList = [];
      }
    },

    // 加载订单商品信息
    async loadOrderProductInfo(orderNo) {
      try {
        const res = await this.$get('/order/detail', { orderNo });
        if (res.code === 200 && res.data) {
          const order = res.data;
          const firstItem = order.items && order.items.length > 0 ? order.items[0] : {};
          this.interventionInfo.productImage = this.parseProductImage(firstItem.productImage);
          this.interventionInfo.productName = firstItem.productName || '商品';
          this.interventionInfo.spec = firstItem.productSpec || '';
          this.interventionInfo.productPrice = firstItem.unitPrice || 0;
          this.interventionInfo.productCount = firstItem.quantity || 1;

          // 判断当前用户角色（同一账户可切换买家/卖家，使用store中的角色状态）
          if (this.$store.state.isSeller) {
            this.currentUserRole = 2; // 卖家
          } else {
            this.currentUserRole = 1; // 买家
          }
        }
      } catch (err) {
        console.error('加载商品信息失败:', err);
      }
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

    previewImage(index) {
      const fullUrls = this.evidenceImages.map(img => imageUtil.getImageUrl(img));
      uni.previewImage({ urls: fullUrls, current: index });
    },

    previewEvidenceImage(evidenceIdx, imgIdx) {
      const item = this.allEvidenceList[evidenceIdx];
      if (!item || !item.images || item.images.length === 0) return;
      uni.previewImage({ urls: item.images, current: item.images[imgIdx] || item.images[0] });
    },

    copyInterventionNo() {
      uni.setClipboardData({
        data: this.interventionNo,
        success: () => { uni.showToast({ title: '已复制', icon: 'success' }); }
      });
    },

    copyOrderNo() {
      uni.setClipboardData({
        data: this.interventionInfo.orderNo,
        success: () => { uni.showToast({ title: '已复制', icon: 'success' }); }
      });
    },

    goToOrderDetail() {
      uni.navigateTo({
        url: `/subpages/order/others/orderDetail?orderNo=${this.interventionInfo.orderNo}`
      });
    },

    handleAction(action) {
      const actions = {
        viewOrder: () => { this.goToOrderDetail(); },
        supplementEvidence: () => {
          uni.navigateTo({
            url: `/subpages/order/interventionSupplement/interventionSupplement?interventionNo=${this.interventionNo}&orderNo=${this.interventionInfo.orderNo}&userType=${this.currentUserRole}`
          });
        },
        contactService: () => {
          // 平台介入场景：跳转平台客服联系方式页（非卖家联系方式）
          uni.navigateTo({
            url: '/subpages/mine/others/customer-service'
          });
        },
        cancelIntervention: () => {
          uni.showModal({
            title: '确认撤销',
            content: '撤销后介入申请将关闭，订单将恢复到介入前的状态。确定撤销吗？',
            success: (res) => {
              if (res.confirm) {
                this.$post('/order/intervention/cancel', {
                  interventionNo: this.interventionNo
                }).then(res => {
                  if (res.code === 200) {
                    uni.showToast({ title: '已撤销', icon: 'success' });
                    setTimeout(() => { uni.navigateBack(); }, 1500);
                  } else {
                    uni.showToast({ title: res.msg || '撤销失败', icon: 'none' });
                  }
                }).catch(() => {
                  uni.showToast({ title: '撤销失败', icon: 'none' });
                });
              }
            }
          });
        }
      };
      const handler = actions[action];
      if (handler) handler();
    }
  }
};
</script>

<style scoped lang="scss">
.intervention-detail-page {
  width: 100%;
  min-height: 100vh;
  background-color: #f5f5f5;
  box-sizing: border-box;
}

.page-content {
  padding: 20rpx;
  padding-bottom: 160rpx;
  box-sizing: border-box;
  width: 100%;
}

/* 状态卡片 */
.status-card {
  background: linear-gradient(135deg, #ff9500, #ff6700);
  border-radius: 16rpx;
  padding: 40rpx 30rpx;
  margin-bottom: 20rpx;
  color: #fff;
  box-sizing: border-box;

  &.status-0 { background: linear-gradient(135deg, #ff9500, #ff6700); }
  &.status-1 { background: linear-gradient(135deg, #ff9500, #ff6700); }
  &.status-2 { background: linear-gradient(135deg, #ff6700, #e85d04); }
  &.status-3 { background: linear-gradient(135deg, #43b581, #2ecc71); }
  &.status-4 { background: linear-gradient(135deg, #a8a8a8, #636363); }

  .status-header {
    display: flex;
    align-items: center;
    gap: 20rpx;
    margin-bottom: 10rpx;

    .status-text {
      font-size: 36rpx;
      font-weight: bold;
    }
  }

  .status-desc {
    font-size: 26rpx;
    opacity: 0.9;
    margin-top: 10rpx;
  }

  .status-estimate {
    display: flex;
    align-items: center;
    gap: 10rpx;
    margin-top: 20rpx;
    padding: 15rpx 20rpx;
    background-color: rgba(255, 255, 255, 0.2);
    border-radius: 8rpx;
    font-size: 24rpx;
  }
}

/* 平台受理提示 */
.platform-notice {
  display: flex;
  align-items: flex-start;
  gap: 12rpx;
  background-color: #ecf5ff;
  border: 1rpx solid #d9ecff;
  border-radius: 16rpx;
  padding: 24rpx 28rpx;
  margin-bottom: 20rpx;

  .notice-text {
    font-size: 26rpx;
    color: #409eff;
    line-height: 1.6;
    flex: 1;
  }
}

/* 判决结果 */
.judgment-section {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;
  box-sizing: border-box;
  overflow: hidden;

  .section-title {
    font-size: 28rpx;
    font-weight: bold;
    color: #333;
    margin-bottom: 20rpx;
  }

  .judgment-card {
    padding: 30rpx;
    border-radius: 12rpx;
    background-color: #f0f9eb;

    &.result-1 { background-color: #f0f9eb; }
    &.result-2 { background-color: #e8f4fd; }
    &.result-3 { background-color: #fff7e6; }

    .judgment-header {
      display: flex;
      align-items: center;
      gap: 15rpx;
      margin-bottom: 15rpx;

      .judgment-text {
        font-size: 32rpx;
        font-weight: bold;
        color: #333;
      }
    }

    .judgment-time {
      font-size: 24rpx;
      color: #999;
    }

    .judgment-refund {
      display: flex;
      align-items: center;
      margin-bottom: 10rpx;
      font-size: 28rpx;

      .refund-label {
        color: #666;
      }

      .refund-amount {
        color: #f56c6c;
        font-weight: bold;
      }
    }
  }
}

/* 处理进度 */
.progress-section {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;
  box-sizing: border-box;
  overflow: hidden;

  .section-title {
    font-size: 28rpx;
    font-weight: bold;
    color: #333;
    margin-bottom: 20rpx;
  }

  .progress-list {
    position: relative;
    padding-left: 40rpx;

    .progress-item {
      position: relative;
      padding-bottom: 30rpx;

      &:last-child {
        padding-bottom: 0;
      }

      &.latest .progress-text {
        color: #ff6700;
        font-weight: bold;
      }

      .progress-dot {
        position: absolute;
        left: -40rpx;
        top: 5rpx;
        width: 12rpx;
        height: 12rpx;
        border-radius: 50%;
        background-color: #ddd;
      }

      &.active .progress-dot {
        background-color: #ff6700;
      }

      &.latest .progress-dot {
        width: 16rpx;
        height: 16rpx;
        top: 3rpx;
        left: -42rpx;
      }

      .progress-line {
        position: absolute;
        left: -34rpx;
        top: 20rpx;
        width: 2rpx;
        height: calc(100% - 10rpx);
        background-color: #eee;
      }

      &.latest .progress-line {
        left: -34rpx;
      }

      .progress-content {
        display: flex;
        flex-direction: column;
        gap: 6rpx;

        .progress-text {
          font-size: 28rpx;
          color: #333;
        }

        .progress-desc {
          font-size: 24rpx;
          color: #666;
          line-height: 1.5;
        }

        .progress-time {
          font-size: 24rpx;
          color: #999;
        }
      }
    }
  }
}

/* 通用白色卡片区域 */
.info-section,
.evidence-section {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;
  box-sizing: border-box;
  overflow: hidden;

  .section-title {
    font-size: 28rpx;
    font-weight: bold;
    color: #333;
    margin-bottom: 20rpx;
  }
}

/* 信息列表 */
.info-list {
  .info-item {
    display: flex;
    justify-content: space-between;
    align-items: flex-start;
    padding: 20rpx 0;
    border-bottom: 1rpx solid #f5f5f5;

    &:last-child {
      border-bottom: none;
    }

    &.info-item-block {
      flex-direction: column;
      gap: 16rpx;
    }

    .info-label {
      font-size: 26rpx;
      color: #666;
      flex-shrink: 0;
      margin-right: 20rpx;
    }

    .info-value {
      font-size: 26rpx;
      color: #333;
      display: flex;
      align-items: center;
      gap: 20rpx;
      text-align: right;

      .copy-btn {
        font-size: 24rpx;
        color: #ff6700;
      }
    }

    .info-desc-content {
      width: 100%;
      padding: 20rpx;
      background-color: #f7f7f7;
      border-radius: 8rpx;
      box-sizing: border-box;

      text {
        font-size: 26rpx;
        color: #333;
        line-height: 1.6;
        word-break: break-all;
      }
    }
  }
}

/* 证据材料 */
.evidence-item {
  margin-bottom: 24rpx;
  padding-bottom: 24rpx;
  border-bottom: 1rpx solid #f0f0f0;

  &:last-child {
    margin-bottom: 0;
    padding-bottom: 0;
    border-bottom: none;
  }
}

.evidence-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16rpx;
}

.evidence-role {
  font-size: 24rpx;
  font-weight: bold;
  padding: 4rpx 16rpx;
  border-radius: 8rpx;
}

.role-buyer {
  color: #1890ff;
  background: #e6f7ff;
}

.role-seller {
  color: #ff6700;
  background: #fff7e6;
}

.role-platform {
  color: #52c41a;
  background: #f6ffed;
}

.evidence-time {
  font-size: 22rpx;
  color: #999;
}

.image-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 20rpx;
  margin-bottom: 20rpx;

  .evidence-image {
    width: 200rpx;
    height: 200rpx;
    border-radius: 8rpx;
    background-color: #f5f5f5;
  }
}

.evidence-desc {
  padding: 20rpx;
  background-color: #f7f7f7;
  border-radius: 8rpx;
  font-size: 26rpx;
  line-height: 1.6;

  .desc-label {
    color: #666;
    font-weight: bold;
  }

  .desc-text {
    color: #666;
  }
}

/* 订单卡片 */
.order-card {
  .order-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding-bottom: 15rpx;
    border-bottom: 1rpx solid #f5f5f5;
    margin-bottom: 15rpx;

    .order-no {
      font-size: 26rpx;
      color: #666;
    }
  }

  .product-row {
    display: flex;
    gap: 20rpx;

    .product-image {
      width: 140rpx;
      height: 140rpx;
      border-radius: 8rpx;
      background-color: #f5f5f5;
      flex-shrink: 0;
    }

    .product-detail {
      flex: 1;
      display: flex;
      flex-direction: column;
      justify-content: space-between;

      .product-name {
        font-size: 28rpx;
        color: #333;
        overflow: hidden;
        text-overflow: ellipsis;
        display: -webkit-box;
        -webkit-line-clamp: 2;
        -webkit-box-orient: vertical;
      }

      .product-spec {
        font-size: 24rpx;
        color: #999;
      }

      .product-price-row {
        display: flex;
        justify-content: space-between;
        align-items: center;

        .product-price {
          font-size: 28rpx;
          color: #ff5500;
          font-weight: bold;
        }

        .product-count {
          font-size: 24rpx;
          color: #666;
        }
      }
    }
  }
}

.supplement-banner {
  margin: 20rpx 24rpx 0;
  padding: 24rpx;
  background: #fff7f0;
  border: 1rpx solid #ffd2b0;
  border-radius: 16rpx;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16rpx;
}
.supplement-banner-main {
  display: flex;
  align-items: flex-start;
  gap: 12rpx;
  flex: 1;
  min-width: 0;
}
.supplement-banner-text {
  display: flex;
  flex-direction: column;
  gap: 6rpx;
}
.supplement-title {
  font-size: 28rpx;
  color: #333;
  font-weight: 600;
}
.supplement-desc {
  font-size: 24rpx;
  color: #888;
}
.supplement-banner-btn {
  flex-shrink: 0;
  padding: 10rpx 22rpx;
  border-radius: 28rpx;
  background: linear-gradient(135deg, #ff9500, #ff6700);
  color: #fff;
  font-size: 24rpx;
}

/* 底部操作栏 */
.footer-toolbar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 99;
  background-color: #fff;
  border-top: 1rpx solid #eee;
  padding: 20rpx 30rpx;

  .button-group {
    display: flex;
    gap: 20rpx;
    justify-content: flex-end;

    .action-btn {
      height: 60rpx;
      line-height: 60rpx;
      padding: 0 30rpx;
      border-radius: 30rpx;
      font-size: 26rpx;
      border: none;

      &.btn-default {
        background-color: #fff;
        color: #666;
        border: 1rpx solid #dcdee0;
      }

      &.btn-warning {
        background-color: #fff;
        color: #ff9900;
        border: 1rpx solid #ff9900;
      }

      &.btn-primary {
        background: linear-gradient(135deg, #ff9500, #ff6700);
        color: #fff;
      }
    }

    .action-btn::after {
      border: none;
    }
  }

  .safe-area-inset-bottom {
    height: env(safe-area-inset-bottom);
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
</style>
