<template>
  <view class="refund-detail-page">
    <view class="page-content">
      <!-- 退款状态卡片 -->
      <view class="status-card" :class="'status-' + refundInfo.status">
        <view class="status-header">
          <u-icon :name="statusIcon" size="40" :color="statusColor"></u-icon>
          <text class="status-text">{{statusText}}</text>
        </view>
        <view class="status-desc" v-if="statusDesc">
          <text>{{statusDesc}}</text>
        </view>
        <!-- 倒计时 -->
        <view class="status-countdown" v-if="showCountdown">
          <u-icon name="clock" size="16" color="#fff"></u-icon>
          <text>{{countdownText}}</text>
        </view>
      </view>

      <!-- 退货物流信息（移到顶部醒目位置，已填写物流时显示） -->
      <view class="return-logistics-card" v-if="refundInfo.returnExpressNo">
        <view class="section-title">
          <u-icon name="car" size="16" color="#ff6700"></u-icon>
          <text style="margin-left: 8rpx;">退货物流</text>
        </view>
        <view class="info-list">
          <view class="info-item">
            <text class="info-label">快递公司</text>
            <text class="info-value">{{refundInfo.returnExpressCompany}}</text>
          </view>
          <view class="info-item">
            <text class="info-label">快递单号</text>
            <view class="info-value">
              <text>{{refundInfo.returnExpressNo}}</text>
              <text class="copy-btn" @click="copyExpressNo">复制</text>
            </view>
          </view>
          <view class="info-item" v-if="refundInfo.returnShipTime">
            <text class="info-label">寄出时间</text>
            <text class="info-value">{{formatProgressTime(refundInfo.returnShipTime)}}</text>
          </view>
        </view>
        <view class="logistics-track-btn" @click="viewReturnLogistics">
          <text class="track-text">查看物流</text>
          <text class="track-arrow">></text>
        </view>
      </view>

      <!-- 商品信息 -->
      <view class="product-section">
        <view class="section-title">商品信息</view>
        <view class="product-card">
          <image
            class="product-image"
            :src="refundInfo.productImage"
            mode="aspectFill"
          ></image>
          <view class="product-info">
            <text class="product-name">{{refundInfo.productName}}</text>
            <text class="product-spec">{{refundInfo.spec || '默认规格'}}</text>
            <view class="product-price-row">
              <!-- ✅ P2-ORDER-1修复: 使用$formatPrice统一价格格式 -->
              <text class="product-price">{{$formatPrice(refundInfo.productPrice)}}</text>
              <text class="product-count">x{{refundInfo.productCount}}</text>
            </view>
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
            :class="{active: item.active, latest: item.latest, 'role-buyer': item.role === 'buyer', 'role-seller': item.role === 'seller', 'role-platform': item.role === 'platform', 'role-system': item.role === 'system'}"
          >
            <view class="progress-dot"></view>
            <view class="progress-line" v-if="index < progressList.length - 1"></view>
            <view class="progress-content">
              <text class="progress-text">{{item.text}}</text>
              <text class="progress-desc" v-if="item.desc">{{item.desc}}</text>
              <text class="progress-time" v-if="item.time">{{formatProgressTime(item.time)}}</text>
            </view>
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
            <text class="evidence-time" v-if="item.time">{{formatProgressTime(item.time)}}</text>
          </view>
          <view class="image-grid" v-if="item.images && item.images.length > 0">
            <image
              v-for="(image, imgIdx) in item.images"
              :key="imgIdx"
              class="evidence-image"
              :src="image"
              mode="aspectFill"
              @click="previewEvidenceByIndex(idx, imgIdx)"
            ></image>
          </view>
          <view class="evidence-desc" v-if="item.desc">
            <text class="desc-label">说明：</text>
            <text class="desc-text">{{item.desc}}</text>
          </view>
        </view>
      </view>

      <!-- 退款信息 -->
      <view class="refund-info-section">
        <view class="section-title">退款信息</view>
        <view class="info-list">
          <view class="info-item">
            <text class="info-label">退款编号</text>
            <view class="info-value">
              <text>{{refundNo}}</text>
              <text class="copy-btn" @click="copyRefundNo">复制</text>
            </view>
          </view>
          <view class="info-item">
            <text class="info-label">订单编号</text>
            <view class="info-value">
              <text>{{refundInfo.orderNo}}</text>
              <text class="copy-btn" @click="copyOrderNo">复制</text>
            </view>
          </view>
          <view class="info-item">
            <text class="info-label">退款类型</text>
            <text class="info-value">{{refundTypeText}}</text>
          </view>
          <view class="info-item">
            <text class="info-label">退款金额</text>
            <!-- ✅ P2-ORDER-1修复: 使用$formatPrice统一价格格式 -->
            <text class="info-value highlight">{{$formatPrice(refundInfo.refundAmount)}}</text>
          </view>
          <view class="info-item">
            <text class="info-label">退款原因</text>
            <text class="info-value">{{refundInfo.refundReason}}</text>
          </view>
          <view class="info-item info-item-block" v-if="refundInfo.description">
            <text class="info-label">退款说明</text>
            <text class="info-value">{{refundInfo.description}}</text>
          </view>
          <view class="info-item">
            <text class="info-label">申请时间</text>
            <text class="info-value">{{refundInfo.applyTime}}</text>
          </view>
          <view class="info-item" v-if="refundInfo.handleTime">
            <text class="info-label">处理时间</text>
            <text class="info-value">{{refundInfo.handleTime}}</text>
          </view>
          <view class="info-item" v-if="refundInfo.refundTime">
            <text class="info-label">退款时间</text>
            <text class="info-value">{{refundInfo.refundTime}}</text>
          </view>
        </view>
      </view>

      <!-- 卖家退货地址（退货退款且卖家已同意后显示，refundStatus>=2且非拒绝状态6） -->
      <view class="return-address-section" v-if="refundInfo.refundType === 2 && refundInfo.refundStatus >= 2 && refundInfo.refundStatus !== 6 && sellerReturnAddress">
        <view class="section-title">退货地址</view>
        <view class="return-address-card">
          <view class="address-row">
            <text class="address-name">{{sellerReturnAddress.name}}</text>
            <text class="address-phone">{{sellerReturnAddress.phone}}</text>
          </view>
          <view class="address-detail">
            <text>{{sellerReturnAddress.province}}{{sellerReturnAddress.city}}{{sellerReturnAddress.area}}{{sellerReturnAddress.address}}</text>
          </view>
          <view class="address-copy" @click="copySellerAddress">
            <u-icon name="file-text" size="14" color="#1989fa"></u-icon>
            <text class="copy-text">一键复制</text>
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

    <!-- 卖家同意退款弹窗（支持调整金额） -->
    <u-popup v-model="showAgreeDialog" mode="center" :round="16" :closeable="true" @close="showAgreeDialog=false">
      <view class="agree-dialog">
        <view class="agree-dialog-title">{{ refundInfo.refundType === 2 ? '同意退货' : '同意退款' }}</view>
        <view class="agree-amount-area">
          <text class="agree-amount-prefix">¥</text>
          <input class="agree-amount-input" type="digit" v-model="agreeRefundAmount" :placeholder="$formatPrice(refundInfo.refundAmount, { showSymbol: false })" />
        </view>
        <view class="agree-origin">买家申请 {{ $formatPrice(refundInfo.refundAmount) }}，可修改实际退款金额</view>
        <view v-if="agreeRefundAmount && Number(agreeRefundAmount) < Number(refundInfo.refundAmount)" class="agree-tip">将进行部分退款</view>
        <view class="agree-dialog-btns">
          <button class="agree-btn cancel" @click="showAgreeDialog=false">取消</button>
          <button class="agree-btn confirm" @click="confirmAgreeRefund">确认</button>
        </view>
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
      refundNo: '',
      refundInfo: {
        orderNo: '',
        status: 1, // 默认状态1=申请中（与后端refund_status一致）
        refundType: 1,
        refundReason: '',
        refundAmount: 0,
        description: '',
        applyTime: '',
        handleTime: '',
        refundTime: '',
        sellerResponse: '',
        supplementTime: '',
        supplementDescription: '',
        auditTime: '',
        auditRemark: '',
        returnShipTime: '',
        returnRemark: '',
        returnExpressNo: '',
        returnExpressCompany: '',
        productImage: '',
        productName: '',
        spec: '',
        productPrice: 0,
        productCount: 1
      },
      evidenceImages: [],
      supplementImages: [],
      sellerEvidenceImages: [],
      refundEvidenceList: [],
      eventLogs: [], // 后端事件日志
      sellerReturnAddress: null,
      countdownSeconds: 0,
      countdownTimer: null,
      showAgreeDialog: false,
      agreeRefundAmount: ''
    };
  },
  computed: {
    isSeller() {
      return this.$store.state.isSeller;
    },
    // 退款状态配置（状态码与后端refund_status一致：1-5）
    statusConfig() {
      const configs = {
        1: { text: '商家处理中', icon: 'clock', color: '#fff', desc: '卖家需在48小时内处理，超时将自动退款' },
        2: { text: '退款中', icon: 'reload', color: '#fff', desc: '退款处理中' },
        3: { text: '退款成功', icon: 'checkmark-circle', color: '#fff', desc: '退款已到账' },
        4: { text: '退款失败', icon: 'close-circle', color: '#fff', desc: '退款失败，请联系客服' },
        5: { text: '已关闭', icon: 'close-circle', color: '#fff', desc: '售后申请已关闭' },
        6: { text: '卖家已拒绝', icon: 'close-circle', color: '#fff', desc: '卖家拒绝了您的售后申请' },
        7: { text: '平台介入中', icon: 'info-circle', color: '#fff', desc: '平台正在处理您的售后申请' }
      };
      let config = configs[this.refundInfo.status] || configs[1];
      // 退货退款类型(refundType=2)的退款中(status=2)状态，根据returnExpressNo细分
      if (this.refundInfo.status === 2 && this.refundInfo.refundType === 2) {
        if (this.refundInfo.returnExpressNo) {
          config = { text: '买家已退货', icon: 'checkmark-circle', color: '#fff', desc: '退货物流已提交，等待卖家确认收货，超时将自动退款' };
        } else {
          config = { text: '待寄出退货', icon: 'clock', color: '#fff', desc: '请尽快寄回商品并填写物流信息' };
        }
      }
      return config;
    },
    statusIcon() {
      return this.statusConfig.icon;
    },
    statusColor() {
      return this.statusConfig.color;
    },
    statusText() {
      return this.statusConfig.text;
    },
    statusDesc() {
      return this.statusConfig.desc;
    },
    showCountdown() {
      // 申请中(1)的48小时倒计时 或 退货中的10天倒计时
      return this.countdownSeconds > 0;
    },
    // ✅ P2-ORDER-6修复: 使用$formatCountdown统一倒计时格式
    countdownText() {
      // 退货中状态：显示商家确认收货倒计时
      if (this.refundInfo.status === 2 && this.refundInfo.refundType === 2 && this.refundInfo.returnExpressNo) {
        return `商家需在 ${this.$formatCountdown(this.countdownSeconds)} 内确认收货，超时将自动退款`;
      }
      // 申请中状态：通用倒计时
      return `倒计时 ${this.$formatCountdown(this.countdownSeconds)}`;
    },
    refundTypeText() {
      return this.refundInfo.refundType === 1 ? '仅退款' : '退货退款';
    },
    // 所有证据材料（按时间正序，买家卖家混合排列）
    allEvidenceList() {
      const list = [];
      // 1. 买家初始证据（图片或退款说明任一存在即展示）
      if (this.evidenceImages.length > 0 || this.refundInfo.description) {
        list.push({
          role: 'buyer',
          roleText: '买家',
          images: this.evidenceImages.map(img => imageUtil.getImageUrl(img)),
          desc: this.refundInfo.description || '',
          time: this.refundInfo.applyTime || ''
        });
      }
      // 2. 买家旧版补充凭证（兼容旧数据，来自 supplement_images 字段）
      if (this.supplementImages.length > 0 || this.refundInfo.supplementDescription) {
        list.push({
          role: 'buyer',
          roleText: '买家补充',
          images: this.supplementImages.map(img => imageUtil.getImageUrl(img)),
          desc: this.refundInfo.supplementDescription || '',
          time: this.refundInfo.supplementTime || ''
        });
      }
      // 3. 卖家拒绝时的凭证（来自 seller_evidence_images 字段）
      if (this.sellerEvidenceImages.length > 0) {
        list.push({
          role: 'seller',
          roleText: '卖家',
          images: this.sellerEvidenceImages.map(img => imageUtil.getImageUrl(img)),
          desc: this.refundInfo.sellerResponse || '',
          time: this.refundInfo.handleTime || ''
        });
      }
      // 4. 新版补充凭证记录（来自 refund_evidence 表，支持多次提交）
      if (this.refundEvidenceList && this.refundEvidenceList.length > 0) {
        this.refundEvidenceList.forEach(item => {
          let images = [];
          if (item.images) {
            try {
              const parsed = typeof item.images === 'string' ? JSON.parse(item.images) : item.images;
              images = Array.isArray(parsed) ? parsed : [];
            } catch (e) {
              images = [];
            }
          }
          list.push({
            role: item.submitterType === 2 ? 'seller' : 'buyer',
            roleText: item.submitterType === 2 ? '卖家补充' : '买家补充',
            images: images.map(img => imageUtil.getImageUrl(img)),
            desc: item.description || '',
            time: item.createTime || ''
          });
        });
      }
      // 按时间正序排列
      list.sort((a, b) => {
        if (!a.time) return -1;
        if (!b.time) return 1;
        return new Date(String(a.time).replace(/T/,' ').replace(/-/g,'/'))
             - new Date(String(b.time).replace(/T/,' ').replace(/-/g,'/'));
      });
      return list;
    },
    // 退款进度列表 - 优先使用后端事件日志，支持多轮拒绝/重申历史
    progressList() {
      // 如果有后端事件日志，直接使用
      if (this.eventLogs && this.eventLogs.length > 0) {
        const list = this.eventLogs.map((log, index) => ({
          text: log.eventDesc || log.eventType,
          desc: log.eventDetail || '',
          time: log.createTime,
          role: log.eventRole || 'system',
          active: true,
          latest: index === this.eventLogs.length - 1
        }));
        return list;
      }

      // 兜底：后端无事件日志时，从退款单字段构建（兼容旧数据）
      const list = [];
      const info = this.refundInfo;
      const status = info.status;

      list.push({
        text: '发起售后申请',
        desc: [info.refundReason, info.description].filter(Boolean).join(' · ') || '退款',
        time: info.applyTime,
        role: 'buyer'
      });

      if (info.handleTime && info.sellerResponse) {
        let sellerText = '卖家已回复';
        let sellerDesc = info.sellerResponse;
        if (status === 6) {
          sellerText = '卖家拒绝了售后申请';
          sellerDesc = info.sellerResponse ? '原因：' + info.sellerResponse : '';
        } else if (status === 2 || status === 3) {
          if (info.refundType === 2) {
            sellerText = '卖家同意退货';
            sellerDesc = '请尽快寄回商品并填写物流信息';
          } else {
            sellerText = '卖家同意退款';
            sellerDesc = '';
          }
          if (info.sellerResponse && info.sellerResponse !== '同意退货' && info.sellerResponse !== '同意退款') {
            sellerDesc = info.sellerResponse;
          }
        }
        list.push({ text: sellerText, desc: sellerDesc, time: info.handleTime, role: 'seller' });
      }

      if (info.supplementTime) {
        list.push({ text: '买家补充了售后凭证', desc: info.supplementDescription || '', time: info.supplementTime, role: 'buyer' });
      }

      if (info.returnShipTime) {
        const expressInfo = info.returnExpressCompany && info.returnExpressNo
          ? `${info.returnExpressCompany} ${info.returnExpressNo}` : '';
        list.push({ text: '买家已寄出退货商品', desc: expressInfo, time: info.returnShipTime, role: 'buyer' });
      }

      if (info.auditTime) {
        list.push({ text: '平台已介入处理', desc: info.auditRemark || '', time: info.auditTime, role: 'platform' });
      }

      if (status === 3 && info.refundTime) {
        list.push({ text: '退款成功', desc: '退款金额已原路返回', time: info.refundTime, role: 'system' });
      }
      if (status === 4) {
        list.push({ text: '退款失败', desc: '请联系客服处理', time: info.handleTime, role: 'system' });
      }
      if (status === 5) {
        list.push({ text: '售后已关闭', desc: '', time: info.handleTime, role: 'system' });
      }

      list.sort((a, b) => {
        if (!a.time && !b.time) return 0;
        if (!a.time) return 1;
        if (!b.time) return -1;
        return new Date(a.time.replace(/-/g, '/')) - new Date(b.time.replace(/-/g, '/'));
      });

      list.forEach(item => { item.active = true; });
      if (list.length > 0) {
        list[list.length - 1].latest = true;
      }

      return list;
    },
    // 操作按钮（区分买家/卖家）
    actionButtons() {
      const status = this.refundInfo.status;
      const buttons = [];
      // 终态不显示任何按钮
      if (status === 3 || status === 5) return buttons;

      if (this.isSeller) {
        // ===== 卖家按钮 =====
        // 补充凭证 — 非终态常驻
        buttons.push({ text: '补充凭证', type: 'default', action: 'sellerSupplement' });
        if (status === 1) {
          // 商家处理中 - 拒绝、同意退款/退货
          buttons.push(
            { text: '拒绝', type: 'default', action: 'rejectRefund' },
            { text: this.refundInfo.refundType === 2 ? '同意退货' : '同意退款', type: 'primary', action: 'agreeRefund' }
          );
        }
      } else {
        // ===== 买家按钮 =====
        // 补充凭证 — 非终态常驻
        buttons.push({ text: '补充凭证', type: 'default', action: 'supplement' });
        if (status === 1) {
          // 商家处理中 - 撤销售后
          buttons.push({ text: '撤销售后', type: 'danger', action: 'cancel' });
        } else if (status === 2 && this.refundInfo.refundType === 2) {
          // 退款中 + 退货退款类型 - 显示填写退货物流按钮（未填写物流时）
          if (!this.refundInfo.returnExpressNo) {
            buttons.push(
              { text: '填写退货物流', type: 'primary', action: 'returnShipping' }
            );
          }
        } else if (status === 6) {
          // 卖家已拒绝 - 撤销售后、修改申请
          buttons.push(
            { text: '撤销售后', type: 'danger', action: 'cancel' },
            { text: '修改申请', type: 'primary', action: 'modify' }
          );
        } else if (status === 7) {
          // 平台介入中 - 撤销介入
          buttons.push(
            { text: '撤销介入', type: 'danger', action: 'cancelIntervention' }
          );
        }
      }

      return buttons;
    }
  },
  onLoad(options) {
    if (options.refundNo) {
      this.refundNo = options.refundNo;
      this.loadRefundDetail();
    } else if (options.orderNo) {
      this.loadRefundByOrderNo(options.orderNo);
    }
  },
  onShow() {
    // 从子页面（修改申请、补充凭证、拒绝退款等）返回时刷新数据
    if (this.refundNo) {
      this.loadRefundDetail();
    }
  },
  onUnload() {
    if (this.countdownTimer) {
      clearInterval(this.countdownTimer);
    }
  },
  methods: {
    // 格式化时间：2026-02-03 12:32:55
    formatProgressTime(dateStr) {
      if (!dateStr) return '';
      try {
        // 兼容 ISO 格式 "2026-02-03T12:32:55" 和普通格式 "2026-02-03 12:32:55"
        const normalized = dateStr.replace('T', ' ').replace(/-/g, '/');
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

    // 加载退款详情 - 生产级真实API调用
    async loadRefundDetail() {
      try {
        uni.showLoading({ title: '加载中...' });

        // 调用真实API获取退款详情
        const res = await this.$get(`/order/refund/${this.refundNo}`);

        if (res.code === 200 && res.data) {
          const data = res.data;

          this.refundInfo = {
            // 后端返回 bizOrderNo，映射到前端 orderNo 用于显示
            orderNo: data.bizOrderNo || '',
            // 后端返回 refundStatus，映射到前端 status
            status: data.refundStatus !== undefined ? data.refundStatus : 1,
            refundType: data.refundType || 1,
            refundReason: data.refundReason || '',
            refundAmount: data.refundAmount || 0,
            description: data.description || '',
            applyTime: data.createTime || '',
            handleTime: data.sellerResponseTime || '',
            refundTime: data.refundTime || '',
            sellerResponse: data.sellerResponse || '',
            supplementTime: data.supplementTime || '',
            supplementDescription: data.supplementDescription || '',
            auditTime: data.auditTime || '',
            auditRemark: data.auditRemark || '',
            returnShipTime: data.returnShipTime || '',
            returnRemark: data.returnRemark || '',
            returnExpressNo: data.returnExpressNo || '',
            returnExpressCompany: data.returnExpressCompany || '',
            productImage: '',
            productName: '',
            spec: '',
            productPrice: data.refundAmount || 0,
            productCount: 1
          };

          // 解析证据图片JSON
          if (data.evidenceImages) {
            try {
              this.evidenceImages = JSON.parse(data.evidenceImages);
            } catch (e) {
              this.evidenceImages = [];
            }
          } else {
            this.evidenceImages = [];
          }

          // 解析补充凭证图片JSON
          if (data.supplementImages) {
            try {
              const imgs = typeof data.supplementImages === 'string'
                ? JSON.parse(data.supplementImages)
                : data.supplementImages;
              this.supplementImages = Array.isArray(imgs) ? imgs : [];
            } catch (e) {
              this.supplementImages = [];
            }
          } else {
            this.supplementImages = [];
          }

          // 解析卖家凭证图片JSON
          if (data.sellerEvidenceImages) {
            try {
              const imgs = typeof data.sellerEvidenceImages === 'string'
                ? JSON.parse(data.sellerEvidenceImages)
                : data.sellerEvidenceImages;
              this.sellerEvidenceImages = Array.isArray(imgs) ? imgs : [];
            } catch (e) {
              this.sellerEvidenceImages = [];
            }
          } else {
            this.sellerEvidenceImages = [];
          }

          // 解析补充凭证记录列表（来自 refund_evidence 表）
          this.refundEvidenceList = Array.isArray(data.refundEvidenceList) ? data.refundEvidenceList : [];

          // 解析事件日志
          this.eventLogs = Array.isArray(data.eventLogs) ? data.eventLogs : [];

          // 启动倒计时 (仅申请中状态=1)
          if (this.refundInfo.status === 1) {
            this.startCountdown(172800); // 48小时
          }

          // 加载商品信息和卖家退货地址
          if (data.bizOrderNo) {
            this.loadProductInfo(data.bizOrderNo);
          }

        } else {
          throw new Error(res.message || '获取退款详情失败');
        }

        uni.hideLoading();

      } catch (error) {
        uni.hideLoading();
        console.error('加载退款详情失败:', error);
        uni.showToast({
          title: error.message || '加载失败',
          icon: 'none'
        });
      }
    },

    // 通过订单号加载退款详情
    async loadRefundByOrderNo(orderNo) {
      // 直接调用退款API获取退款详情（通过订单号）
      try {
        uni.showLoading({ title: '查询退款信息...' });

        // 调用新API：根据订单号查询退款详情
        const res = await this.$get(`/order/refund/by-order/${orderNo}`);

        if (res.code === 200 && res.data) {
          // 找到退款记录，设置refundNo并加载详情数据
          this.refundNo = res.data.refundNo;

          // 直接使用返回的数据填充页面
          const data = res.data;
          this.refundInfo = {
            orderNo: data.bizOrderNo || '',
            status: data.refundStatus !== undefined ? data.refundStatus : 1,
            refundType: data.refundType || 1,
            refundReason: data.refundReason || '',
            refundAmount: data.refundAmount || 0,
            description: data.description || '',
            applyTime: data.createTime || '',
            handleTime: data.sellerResponseTime || '',
            refundTime: data.refundTime || '',
            sellerResponse: data.sellerResponse || '',
            supplementTime: data.supplementTime || '',
            supplementDescription: data.supplementDescription || '',
            auditTime: data.auditTime || '',
            auditRemark: data.auditRemark || '',
            returnShipTime: data.returnShipTime || '',
            returnRemark: data.returnRemark || '',
            returnExpressNo: data.returnExpressNo || '',
            returnExpressCompany: data.returnExpressCompany || '',
            productImage: '',
            productName: '',
            spec: '',
            productPrice: data.refundAmount || 0,
            productCount: 1
          };

          // 解析凭证图片
          if (data.evidenceImages) {
            try {
              this.evidenceImages = JSON.parse(data.evidenceImages);
            } catch (e) {
              this.evidenceImages = data.evidenceImages.split(',').filter(Boolean);
            }
          }

          // 解析补充凭证图片
          if (data.supplementImages) {
            try {
              const imgs = typeof data.supplementImages === 'string'
                ? JSON.parse(data.supplementImages)
                : data.supplementImages;
              this.supplementImages = Array.isArray(imgs) ? imgs : [];
            } catch (e) {
              this.supplementImages = [];
            }
          }

          // 解析卖家凭证图片
          if (data.sellerEvidenceImages) {
            try {
              const imgs = typeof data.sellerEvidenceImages === 'string'
                ? JSON.parse(data.sellerEvidenceImages)
                : data.sellerEvidenceImages;
              this.sellerEvidenceImages = Array.isArray(imgs) ? imgs : [];
            } catch (e) {
              this.sellerEvidenceImages = [];
            }
          }

          // 解析补充凭证记录列表（来自 refund_evidence 表）
          this.refundEvidenceList = Array.isArray(data.refundEvidenceList) ? data.refundEvidenceList : [];

          // 解析事件日志
          this.eventLogs = Array.isArray(data.eventLogs) ? data.eventLogs : [];

          // 加载商品信息和卖家退货地址
          await this.loadProductInfo(data.bizOrderNo);

          // 如果是申请中状态，启动倒计时
          if (this.refundInfo.status === 1 && this.refundInfo.applyTime) {
            this.calculateCountdown();
          }

          uni.hideLoading();
        } else {
          // 订单没有退款记录
          uni.hideLoading();
          uni.showModal({
            title: '提示',
            content: res.message || '该订单暂无退款记录',
            showCancel: false,
            success: () => {
              uni.navigateBack();
            }
          });
        }
      } catch (error) {
        uni.hideLoading();
        console.error('[退款详情] 通过订单号查询失败:', error);
        uni.showModal({
          title: '错误',
          content: error.message || '无法获取退款信息，请从退款列表进入',
          showCancel: false,
          success: () => {
            uni.navigateBack();
          }
        });
      }
    },

    // 加载商品信息及卖家退货地址
    async loadProductInfo(orderNo) {
      try {
        const orderRes = await this.$get('/order/detail', { orderNo });
        if (orderRes.code === 200 && orderRes.data) {
          const order = orderRes.data;
          const firstItem = order.items && order.items.length > 0 ? order.items[0] : {};

          // 更新商品信息
          this.$set(this.refundInfo, 'productImage', this.parseProductImage(firstItem.productImage));
          this.$set(this.refundInfo, 'productName', firstItem.productName || '商品');
          this.$set(this.refundInfo, 'spec', firstItem.productSpec || '');
          this.$set(this.refundInfo, 'productPrice', order.paymentAmount || order.totalAmount || this.refundInfo.refundAmount);
          this.$set(this.refundInfo, 'productCount', firstItem.quantity || 1);
          // 存储后端返回的配置值，供倒计时使用
          this.$set(this.refundInfo, 'refundAutoApproveHours', order.refundAutoApproveHours);
          this.$set(this.refundInfo, 'autoConfirmDays', order.autoConfirmDays);
        }
      } catch (e) {
        console.error('加载商品信息失败:', e);
      }

      // 退货退款类型时，通过专用接口加载卖家退货地址
      if (this.refundInfo.refundType === 2 && this.refundNo) {
        try {
          const addrRes = await this.$get(`/order/return/address/${this.refundNo}`);
          if (addrRes.code === 200 && addrRes.data) {
            this.sellerReturnAddress = addrRes.data;
          }
        } catch (e) {
          console.warn('加载卖家退货地址失败:', e);
        }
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

    // 计算倒计时
    calculateCountdown() {
      // 情况1：申请中(status=1) → refundAutoApproveHours 倒计时
      if (this.refundInfo.status === 1 && this.refundInfo.applyTime) {
        const hours = this.refundInfo.refundAutoApproveHours || 48;
        const applyTime = new Date(this.refundInfo.applyTime).getTime();
        const deadline = applyTime + hours * 60 * 60 * 1000;
        const remaining = Math.max(0, Math.floor((deadline - Date.now()) / 1000));
        if (remaining > 0) {
          this.startCountdown(remaining);
        }
        return;
      }
      // 情况2：退货中(status=2, refundType=2, 已填物流) → autoConfirmDays 倒计时
      if (this.refundInfo.status === 2 && this.refundInfo.refundType === 2 && this.refundInfo.returnShipTime) {
        const days = this.refundInfo.autoConfirmDays || 10;
        const shipTime = new Date(this.refundInfo.returnShipTime).getTime();
        const deadline = shipTime + days * 24 * 60 * 60 * 1000;
        const remaining = Math.max(0, Math.floor((deadline - Date.now()) / 1000));
        if (remaining > 0) {
          this.startCountdown(remaining);
        }
      }
    },

    // 启动倒计时
    startCountdown(seconds) {
      this.countdownSeconds = seconds;
      this.countdownTimer = setInterval(() => {
        if (this.countdownSeconds > 0) {
          this.countdownSeconds--;
        } else {
          clearInterval(this.countdownTimer);
          this.countdownTimer = null;
        }
      }, 1000);
    },

    // 预览证据材料图片
    previewEvidenceByIndex(evidenceIdx, imgIdx) {
      const item = this.allEvidenceList[evidenceIdx];
      if (item && item.images) {
        uni.previewImage({
          urls: item.images,
          current: item.images[imgIdx]
        });
      }
    },

    // 复制退款编号
    copyRefundNo() {
      uni.setClipboardData({
        data: this.refundNo,
        success: () => {
          uni.showToast({
            title: '已复制退款编号',
            icon: 'success'
          });
        }
      });
    },

    // 复制订单号
    copyOrderNo() {
      uni.setClipboardData({
        data: this.refundInfo.orderNo,
        success: () => {
          uni.showToast({
            title: '已复制订单号',
            icon: 'success'
          });
        }
      });
    },

    // 一键复制卖家退货地址
    copySellerAddress() {
      if (!this.sellerReturnAddress) return;
      const addr = this.sellerReturnAddress;
      const text = `${addr.name} ${addr.phone}\n${addr.province || ''}${addr.city || ''}${addr.area || ''}${addr.address || ''}`;
      uni.setClipboardData({
        data: text,
        success: () => {
          uni.showToast({ title: '地址已复制', icon: 'success' });
        }
      });
    },

    // 复制快递单号
    copyExpressNo() {
      uni.setClipboardData({
        data: this.refundInfo.returnExpressNo,
        success: () => {
          uni.showToast({ title: '已复制快递单号', icon: 'success' });
        }
      });
    },

    // 查看退货物流详情
    viewReturnLogistics() {
      uni.navigateTo({
        url: `/subpages/order/others/logisticsDetail?expressNo=${this.refundInfo.returnExpressNo}&expressCompany=${encodeURIComponent(this.refundInfo.returnExpressCompany)}`
      });
    },

    // 处理操作
    handleAction(action) {
      const actions = {
        // 联系商家
        contactSeller: () => {
          const targetUserId = this.refundInfo.sellerId || this.refundInfo.order?.sellerId;
          this.openContactOptions(targetUserId);
        },

        // 补充凭证
        supplement: () => {
          uni.navigateTo({
            url: `/subpages/order/refundSupplement/refundSupplement?refundNo=${this.refundNo}`
          });
        },

        // 卖家补充凭证
        sellerSupplement: () => {
          uni.navigateTo({
            url: `/subpages/order/refundSupplement/refundSupplement?refundNo=${this.refundNo}&role=seller`
          });
        },

        // 撤销申请
        cancel: () => {
          uni.showModal({
            title: '提示',
            content: '确定要撤销售后申请吗？',
            success: (res) => {
              if (res.confirm) {
                this.cancelRefund();
              }
            }
          });
        },

        // 修改申请
        modify: () => {
          uni.navigateTo({
            url: `/subpages/order/refundApply/refundApply?orderNo=${this.refundInfo.orderNo}&modify=true&refundNo=${this.refundNo}`
          });
        },

        // 填写退货物流
        returnShipping: () => {
          uni.navigateTo({
            url: `/subpages/order/others/returnShipping?refundNo=${this.refundNo}`
          });
        },

        // 申请平台介入
        intervention: () => {
          uni.navigateTo({
            url: `/subpages/order/interventionApply/interventionApply?orderNo=${this.refundInfo.orderNo}`
          });
        },

        // 卖家同意退款 - 弹出金额调整弹窗
        agreeRefund: () => {
          this.agreeRefundAmount = this.refundInfo.refundAmount.toString();
          this.showAgreeDialog = true;
        },

        // 卖家拒绝退款
        rejectRefund: () => {
          uni.navigateTo({
            url: `/subpages/order/others/rejectRefund?orderNo=${this.refundInfo.orderNo}`
          });
        },

        // 买家撤销介入
        cancelIntervention: () => {
          uni.showModal({
            title: '撤销介入',
            content: '确定要撤销平台介入吗？撤销后订单将恢复到之前的状态。',
            success: (res) => {
              if (res.confirm) {
                this.doCancelIntervention();
              }
            }
          });
        }
      };

      const handler = actions[action];
      if (handler) {
        handler();
      }
    },

    // 撤销退款
    async cancelRefund() {
      try {
        const res = await this.$post(`/order/refund/cancel?refundNo=${this.refundNo}`);

        if (res.code === 200) {
          uni.showToast({
            title: '已撤销售后申请',
            icon: 'success'
          });

          setTimeout(() => {
            uni.navigateBack();
          }, 1500);
        } else {
          throw new Error(res.message || '撤销失败');
        }

      } catch (error) {
        uni.showToast({
          title: error.message || '操作失败',
          icon: 'none'
        });
      }
    },

    // 撤销平台介入
    async doCancelIntervention() {
      try {
        uni.showLoading({ title: '处理中...' });
        // 先通过orderNo获取介入记录
        const interventionRes = await this.$get(`/order/intervention/by-order/${this.refundInfo.orderNo}`);
        if (interventionRes.code !== 200 || !interventionRes.data) {
          throw new Error('未找到介入记录');
        }
        const interventionNo = interventionRes.data.interventionNo;
        // 调用撤销接口
        const res = await this.$post('/order/intervention/cancel', { interventionNo });
        if (res.code === 200) {
          uni.showToast({ title: '已撤销介入', icon: 'success' });
          setTimeout(() => {
            this.loadRefundDetail();
          }, 1500);
        } else {
          throw new Error(res.message || '撤销失败');
        }
      } catch (error) {
        uni.showToast({ title: error.message || '操作失败', icon: 'none' });
      } finally {
        uni.hideLoading();
      }
    },

    // 确认同意退款（从弹窗提交）
    confirmAgreeRefund() {
      const amount = Number(this.agreeRefundAmount);
      if (isNaN(amount) || amount <= 0) {
        uni.showToast({ title: '请输入有效的退款金额', icon: 'none' });
        return;
      }
      if (amount > Number(this.refundInfo.refundAmount)) {
        uni.showToast({ title: '退款金额不能超过申请金额', icon: 'none' });
        return;
      }
      this.showAgreeDialog = false;
      this.doAgreeRefund(amount);
    },

    // 卖家同意退款
    async doAgreeRefund(refundAmount) {
      try {
        const params = {
          orderNo: this.refundInfo.orderNo,
          response: this.refundInfo.refundType === 2 ? '同意退货' : '同意退款'
        };
        // 传入实际退款金额
        if (refundAmount != null) {
          params.refundAmount = refundAmount;
        }
        const res = await this.$post('/order/refund/seller/agree', params);
        if (res.code === 200) {
          uni.showToast({ title: '操作成功', icon: 'success' });
          setTimeout(() => {
            this.loadRefundDetail();
          }, 1500);
        } else {
          uni.showToast({ title: res.message || '操作失败', icon: 'none' });
        }
      } catch (error) {
        uni.showToast({ title: error.message || '操作失败', icon: 'none' });
      }
    },

    // 卖家拒绝退款
    async doRejectRefund(reason) {
      try {
        const res = await this.$post('/order/refund/seller/reject', {
          orderNo: this.refundInfo.orderNo,
          response: reason
        });
        if (res.code === 200) {
          uni.showToast({ title: '已拒绝', icon: 'success' });
          setTimeout(() => {
            this.loadRefundDetail();
          }, 1500);
        } else {
          uni.showToast({ title: res.message || '操作失败', icon: 'none' });
        }
      } catch (error) {
        uni.showToast({ title: error.message || '操作失败', icon: 'none' });
      }
    }
  }
};
</script>

<style scoped lang="scss">
.refund-detail-page {
  width: 100%;
  min-height: 100vh;
  background-color: #f5f5f5;
  box-sizing: border-box;
}

/* 页面内容 */
.page-content {
  padding: 20rpx;
  padding-bottom: 160rpx;
  box-sizing: border-box;
  width: 100%;
}

/* 状态卡片（状态码1-5） */
.status-card {
  background: linear-gradient(135deg, #f093fb 0%, #f5576c 100%);
  border-radius: 16rpx;
  padding: 40rpx 30rpx;
  margin-bottom: 20rpx;
  color: #fff;
  box-sizing: border-box;

  &.status-1 { background: linear-gradient(135deg, #43b581 0%, #2ecc71 100%); } /* 商家处理中 */
  &.status-2 { background: linear-gradient(135deg, #4facfe 0%, #00f2fe 100%); } /* 退款中 */
  &.status-3 { background: linear-gradient(135deg, #43b581 0%, #2ecc71 100%); } /* 退款成功 */
  &.status-4 { background: linear-gradient(135deg, #f56c6c 0%, #c23616 100%); } /* 退款失败 */
  &.status-5 { background: linear-gradient(135deg, #a8a8a8 0%, #636363 100%); } /* 已关闭 */
  &.status-6 { background: linear-gradient(135deg, #f56c6c 0%, #c23616 100%); } /* 卖家已拒绝 */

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

  .status-countdown {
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

/* 退款进度 */
.progress-section {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;
  box-sizing: border-box;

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

      /* 覆盖全局 .role-buyer/.role-seller 的背景色，进度条目不需要背景 */
      &.role-buyer,
      &.role-seller,
      &.role-platform,
      &.role-system {
        background: transparent;
        color: inherit;
      }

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

      &.role-seller.active .progress-dot {
        background-color: #1989fa;
      }

      &.role-platform.active .progress-dot {
        background-color: #ff9500;
      }

      &.role-system.active .progress-dot {
        background-color: #43b581;
      }

      &.latest .progress-dot {
        width: 16rpx;
        height: 16rpx;
        top: 3rpx;
      }

      .progress-line {
        position: absolute;
        left: -34rpx;
        top: 20rpx;
        width: 2rpx;
        height: calc(100% - 10rpx);
        background-color: #eee;
      }

      .progress-content {
        display: flex;
        flex-direction: column;
        gap: 10rpx;

        .progress-text {
          font-size: 28rpx;
          color: #333;
        }

        .progress-desc {
          font-size: 24rpx;
          color: #666;
        }

        .progress-time {
          font-size: 24rpx;
          color: #999;
        }
      }
    }
  }
}

/* 退货物流卡片（醒目位置） */
.return-logistics-card {
  background: #fff;
  border-radius: 16rpx;
  margin-bottom: 20rpx;
  padding: 30rpx;
  box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.04);
  box-sizing: border-box;

  .section-title {
    display: flex;
    align-items: center;
    font-size: 28rpx;
    font-weight: bold;
    color: #333;
    margin-bottom: 20rpx;
  }

  .logistics-track-btn {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 20rpx 0 0;
    margin-top: 16rpx;
    border-top: 1rpx solid #f5f5f5;

    .track-text {
      font-size: 28rpx;
      color: #1989fa;
    }
    .track-arrow {
      color: #999;
      font-size: 28rpx;
    }
  }
}

/* 退款信息、商品信息等区域 */
.refund-info-section,
.evidence-section,
.return-address-section,
.product-section {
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

/* 证据材料条目 */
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

.evidence-time {
  font-size: 22rpx;
  color: #999;
}

.evidence-desc {
  padding: 20rpx;
  background-color: #fff;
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

/* 信息列表 */
.info-list {
  .info-item {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 20rpx 0;
    border-bottom: 1rpx solid #f5f5f5;

    &:last-child {
      border-bottom: none;
    }

    .info-label {
      font-size: 26rpx;
      color: #666;
    }

    .info-value {
      font-size: 26rpx;
      color: #333;
      display: flex;
      align-items: center;
      gap: 20rpx;

      &.highlight {
        font-size: 32rpx;
        color: #ff5500;
        font-weight: bold;
      }

      .copy-btn {
        font-size: 24rpx;
        color: #ff6700;
      }
    }
  }
}

/* 退货地址卡片 */
.return-address-card {
  background-color: #f7f7f7;
  border-radius: 12rpx;
  padding: 24rpx;

  .address-row {
    display: flex;
    align-items: center;
    gap: 20rpx;
    margin-bottom: 12rpx;

    .address-name {
      font-size: 28rpx;
      color: #333;
      font-weight: bold;
    }

    .address-phone {
      font-size: 26rpx;
      color: #666;
    }
  }

  .address-detail {
    font-size: 26rpx;
    color: #666;
    line-height: 1.5;
  }

  .address-copy {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 8rpx;
    margin-top: 20rpx;
    padding-top: 16rpx;
    border-top: 1rpx solid #eee;

    .copy-text {
      font-size: 26rpx;
      color: #ff6700;
    }
  }
}

/* 证据图片 */
.image-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 20rpx;

  .evidence-image {
    width: 200rpx;
    height: 200rpx;
    border-radius: 8rpx;
    background-color: #f5f5f5;
  }
}

/* 补充凭证 */
.supplement-desc {
  font-size: 26rpx;
  color: #666;
  margin-bottom: 16rpx;
  line-height: 1.5;
}
.supplement-time {
  margin-top: 16rpx;
  .time-text {
    font-size: 24rpx;
    color: #999;
  }
}

/* 查看物流按钮 */
.logistics-track-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20rpx 0;
  margin-top: 16rpx;
  border-top: 1rpx solid #f5f5f5;

  .track-text {
    font-size: 26rpx;
    color: #ff6700;
  }

  .track-arrow {
    font-size: 26rpx;
    color: #ff6700;
    margin-left: 8rpx;
  }
}

/* 商品卡片 */
.product-card {
  display: flex;
  gap: 20rpx;

  .product-image {
    width: 160rpx;
    height: 160rpx;
    border-radius: 8rpx;
    background-color: #f5f5f5;
  }

  .product-info {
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
        font-size: 32rpx;
        color: #ff5500;
        font-weight: bold;
      }

      .product-count {
        font-size: 26rpx;
        color: #666;
      }
    }
  }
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
        background: #fff;
        color: #666;
        border: 1rpx solid #dcdee0;
      }

      &.btn-primary {
        background: linear-gradient(135deg, #ff9500, #ff6700);
        color: #fff;
      }

      &.btn-danger {
        background-color: #fff;
        color: #ee0a24;
        border: 1rpx solid #ee0a24;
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
</style>
