<template>
  <view class="container gradient-bg2">
    <!-- 顶部导航栏 -->
    <view class="nav-bar" :style="{ 'padding-top': statusBarHeight + 'px' }">
      <view class="nav-content">
        <view class="back-btn" @click="handleBack">
          <uni-icons type="left" size="22" color="#333"></uni-icons>
        </view>
        <view class="nav-title">{{ navTitle }}</view>
      </view>
    </view>

    <!-- 加载中 -->
    <view v-if="loading" class="loading-container">
      <uni-icons type="spinner-cycle" size="40" color="#1890ff"></uni-icons>
      <text class="loading-text">加载中...</text>
    </view>

    <!-- 状态内容 -->
    <view v-else-if="statusData" class="status-content">
      <!-- 整体状态卡片 -->
      <view class="status-card">
        <view class="status-icon" :class="statusIconClass">
          <uni-icons :type="statusIconType" size="50" :color="statusIconColor"></uni-icons>
        </view>
        <view class="status-info">
          <view class="status-title" :style="{ color: statusIconColor }">
            {{ statusData.overallStatusText }}
          </view>
          <view class="status-tip">{{ statusData.actionTip }}</view>
        </view>
      </view>


      <!-- 步骤进度 -->
      <view class="steps-card" v-if="statusData.steps && statusData.steps.length">
        <view class="card-title">办理进度</view>
        <view class="steps-container">
          <view
            v-for="(step, index) in statusData.steps"
            :key="index"
            class="step-item"
            :class="'step-' + step.status"
          >
            <view class="step-indicator">
              <view class="step-dot">
                <uni-icons
                  v-if="step.status === 'completed'"
                  type="checkmarkempty"
                  size="14"
                  color="#fff"
                ></uni-icons>
                <uni-icons
                  v-else-if="step.status === 'failed'"
                  type="closeempty"
                  size="14"
                  color="#fff"
                ></uni-icons>
                <text v-else class="step-num">{{ step.index }}</text>
              </view>
              <view v-if="index < statusData.steps.length - 1" class="step-line"></view>
            </view>
            <view class="step-name">{{ step.name }}</view>
          </view>
        </view>
      </view>

      <!-- 渠道状态 -->
      <view class="channels-card" v-if="hasChannelInfo">
        <view class="card-title">支付渠道</view>
        <view class="channel-list">
          <view
            v-for="channel in channelList"
            :key="channel.code"
            class="channel-item"
          >
            <view class="channel-name">{{ channel.name }}</view>
            <view class="channel-status" :style="{ color: channel.statusColor }">
              {{ channel.statusText }}
            </view>
          </view>
        </view>

        <!-- 已开通时不显示实名认证区域 -->
        <template v-if="statusData.overallStatus !== 'SUCCESS'">
        <view v-if="wxRealnameSectionVisible" class="wx-realname-section">
          <view class="realname-divider"></view>
          <view class="realname-header">
            <text class="realname-title">{{ wxRealnameSectionTitle }}</text>
            <text class="realname-status" :class="wxRealnameDisplayStatusClass">
              {{ wxRealnameSectionStatusText }}
            </text>
          </view>
          <view class="realname-tip" :class="{ 'realname-error-tip': wxRealnameRetryVisible }">
            {{ wxRealnameSectionActionTip }}
          </view>

          <view v-if="wxRealnameShowQrcode" class="qrcode-container">
            <image
              class="qrcode-image"
              :src="wxRealnameInfo.realnameQrcodeUrl"
              mode="aspectFit"
              @click="previewQrcode"
              @longpress="saveQrcode"
            ></image>
            <text class="qrcode-tip">点击放大 | 长按保存</text>
          </view>

          <view v-else-if="wxRealnameRetryVisible" class="retry-upload-section">
            <view class="retry-title">请检查以下图片，点击可替换（仅支持JPG、BMP、PNG格式，不超过2M）</view>

            <view class="upload-grid">
              <view class="upload-item" v-for="item in realnameImageList" :key="item.field">
                <text class="upload-label">{{ item.label }}</text>
                <view class="upload-box" @click="chooseImage(item.field)">
                  <image v-if="retryImages[item.field]"
                         :src="retryImages[item.field]"
                         mode="aspectFill"
                         class="upload-preview"></image>
                  <view v-else class="upload-placeholder">
                    <uni-icons type="plusempty" size="30" color="#ccc"></uni-icons>
                    <text class="placeholder-text">点击上传</text>
                  </view>
                  <view v-if="retryImages[item.field]" class="replace-badge">
                    <text class="replace-text">{{ retryImageChanged[item.field] ? '已替换' : '点击替换' }}</text>
                  </view>
                </view>
              </view>
            </view>

            <view v-if="retrySubmitting || retryProcessing" class="retry-feedback-box">
              <view class="retry-feedback-title">
                {{ retrySubmitting ? '正在提交实名认证资料' : '已收到您的实名认证资料' }}
              </view>
              <view class="retry-feedback-text">
                {{ retrySubmitting ? '请稍候，请勿重复点击按钮' : '系统正在处理，请勿刷新页面，页面将自动更新结果' }}
              </view>
            </view>

            <button
              class="retry-btn"
              :loading="retrySubmitting"
              :disabled="retrySubmitting || retryProcessing"
              @click="retryRealNameAuth"
            >
              {{ retryBtnText }}
            </button>
          </view>

          <view v-else-if="wxRealnameManualTriggerVisible" class="retry-upload-section">
            <button class="retry-btn" :loading="retryLoading" @click="triggerWxRealNameAuth">
              手动触发实名认证
            </button>
          </view>
        </view>
        </template>
      </view>

      <!-- 详细信息 -->
      <view class="detail-card" v-if="statusData.overallStatus !== 'SUCCESS' && (statusData.rejectReason || statusData.busiOpenError)">
        <view class="card-title">详细信息</view>
        <view class="detail-item" v-if="statusData.rejectReason">
          <text class="detail-label">拒绝原因：</text>
          <text class="detail-value error">{{ statusData.rejectReason }}</text>
        </view>
        <view class="detail-item" v-if="statusData.busiOpenError">
          <text class="detail-label">失败原因：</text>
          <text class="detail-value error">{{ statusData.busiOpenError }}</text>
        </view>
      </view>

      <!-- 商户信息 -->
      <view class="info-card" v-if="statusData.huifuId">
        <view class="card-title">商户信息</view>
        <view class="info-item">
          <text class="info-label">商户名称</text>
          <text class="info-value">{{ statusData.merchantName || '-' }}</text>
        </view>
        <view class="info-item">
          <text class="info-label">汇付ID</text>
          <text class="info-value">{{ statusData.huifuId }}</text>
        </view>
        <view class="info-item" v-if="statusData.wxChannel && statusData.wxChannel.subMerId">
          <text class="info-label">微信子商户号</text>
          <text class="info-value">{{ statusData.wxChannel.subMerId }}</text>
        </view>
        <view class="info-item" v-if="statusData.aliChannel && statusData.aliChannel.subMerId">
          <text class="info-label">支付宝子商户号</text>
          <text class="info-value">{{ statusData.aliChannel.subMerId }}</text>
        </view>
      </view>

      <!-- 操作按钮 -->
      <view class="action-buttons">
        <!-- 可以重新编辑/补件 -->
        <button
          v-if="canEdit"
          class="action-btn primary"
          @click="editAgain"
        >
          {{ editBtnText }}
        </button>

        <button
          v-if="canRetryWxConfig"
          class="action-btn primary"
          @click="retryWxConfig"
        >
          重新绑定商户
        </button>

        <!-- 可以开通业务 -->
        <button
          v-if="canOpenBusi"
          class="action-btn primary"
          @click="openBusi"
        >
          开通支付业务
        </button>

        <!-- 刷新状态 -->
        <button class="action-btn secondary" @click="refreshStatus">
          刷新状态
        </button>
      </view>
    </view>

    <!-- 无数据 -->
    <view v-else class="empty-container">
      <text class="empty-text">暂无申请记录</text>
      <button class="action-btn primary" @click="goApply">去申请</button>
    </view>
  </view>
</template>

<script>
export default {
  data() {
    return {
      statusBarHeight: 0,
      type: '', // personal, individual, enterprise
      loading: true,
      statusData: null,
      pollTimer: null,       // 轮询定时器
      pollInterval: 5000,    // 轮询间隔（5秒）
      retryImages: {
        storeHeaderPic: '',
        storeIndoorPic: '',
        legalCertFrontPic: '',
        legalCertBackPic: ''
      },
      retryImageChanged: {
        storeHeaderPic: false,
        storeIndoorPic: false,
        legalCertFrontPic: false,
        legalCertBackPic: false
      },
      retryLoading: false,
      retrySubmitting: false,
      retryProcessing: false,
      retryRefreshTimer: null,
      retryRefreshCount: 0,
      retryRefreshMaxCount: 6
    };
  },
  computed: {
    navTitle() {
      const titles = {
        personal: '个人商户',
        individual: '个体户',
        enterprise: '企业商户'
      };
      return titles[this.type] || '审核状态';
    },
    // 状态图标类型
    statusIconType() {
      const status = this.statusData?.overallStatus;
      const iconMap = {
        'ONBOARD_AUDITING': 'spinner-cycle',
        'SUPPLEMENTING': 'spinner-cycle',
        'PROCESSING': 'spinner-cycle',
        'CHANNEL_PROCESSING': 'spinner-cycle',
        'REALNAME_PENDING': 'spinner-cycle',
        'REALNAME_FAILED': 'clear',
        'WX_CONFIG_FAILED': 'clear',
        'AGREEMENT_PENDING': 'info',
        'BUSI_PENDING': 'info',
        'SUCCESS': 'checkbox-filled',
        'ONBOARD_REJECTED': 'clear',
        'SUBMIT_FAILED': 'clear',
        'BUSI_FAILED': 'clear',
        'CHANNEL_FAILED': 'clear',
        'FROZEN': 'locked'
      };
      return iconMap[status] || 'info';
    },
    // 状态图标颜色
    statusIconColor() {
      const colorMap = {
        'green': '#52c41a',
        'blue': '#1890ff',
        'orange': '#fa8c16',
        'red': '#ff4d4f',
        'gray': '#8c8c8c'
      };
      return colorMap[this.statusData?.overallStatusColor] || '#1890ff';
    },
    // 状态图标背景类
    statusIconClass() {
      return 'icon-bg-' + (this.statusData?.overallStatusColor || 'blue');
    },
    // 是否有渠道信息
    hasChannelInfo() {
      if (!this.statusData) return false;
      const { wxChannel, aliChannel, unionChannel, bankChannel } = this.statusData;
      return wxChannel?.status || aliChannel?.status || unionChannel?.status || bankChannel?.status;
    },
    // 渠道列表
    channelList() {
      if (!this.statusData) return [];
      const list = [];
      const channels = ['wxChannel', 'aliChannel', 'unionChannel', 'bankChannel'];
      channels.forEach(key => {
        const channel = this.statusData[key];
        if (channel) {
          list.push(channel);
        }
      });
      return list;
    },
    // 是否可以编辑
    canEdit() {
      const status = this.statusData?.overallStatus;
      return ['ONBOARD_REJECTED', 'SUBMIT_FAILED', 'SUPPLEMENTING', 'BUSI_FAILED', 'CHANNEL_FAILED'].includes(status);
    },
    // 编辑按钮文字
    editBtnText() {
      const status = this.statusData?.overallStatus;
      if (status === 'ONBOARD_REJECTED' || status === 'SUBMIT_FAILED') return '重新提交资料';
      if (status === 'SUPPLEMENTING') return '补充资料';
      if (status === 'BUSI_FAILED' || status === 'CHANNEL_FAILED') return '重新开通';
      return '重新编辑';
    },
    // 是否可以开通业务
    canOpenBusi() {
      return this.statusData?.overallStatus === 'BUSI_PENDING';
    },
    canRetryWxConfig() {
      return this.statusData?.overallStatus === 'WX_CONFIG_FAILED'
        && this.statusData?.canRetryWxConfig === true;
    },
    // 微信实名认证信息（仅当有详细状态时显示）
    wxRealnameInfo() {
      const wxChannel = this.statusData?.wxChannel;
      if (wxChannel && (wxChannel.realnameDisplayStage || wxChannel.realnameStatus)) {
        return wxChannel;
      }
      return null;
    },
    wxRealnameDisplayStage() {
      return this.wxRealnameInfo?.realnameDisplayStage || '';
    },
    wxRealnameSectionVisible() {
      return !!this.wxRealnameInfo && this.statusData?.overallStatus !== 'WX_CONFIG_FAILED';
    },
    wxRealnameShowQrcode() {
      return this.isWxNeedScanStage(this.wxRealnameDisplayStage) && !!this.wxRealnameInfo?.realnameQrcodeUrl;
    },
    // 是否显示实名认证失败重试区
    wxRealnameRetryVisible() {
      if (this.statusData?.overallStatus === 'WX_CONFIG_FAILED') return false;
      return this.wxRealnameDisplayStage === 'FAILED';
    },
    wxRealnameManualTriggerVisible() {
      return this.wxRealnameInfo?.realnameStatus === 'APPLYMENT_STATE_NOAPPLY'
        && this.wxRealnameDisplayStage === 'PROCESSING';
    },
    wxRealnameSectionTitle() {
      const titleMap = {
        AUTH_QR: '微信实名认证',
        CONTACT_QR: '联系人确认',
        FREEZED_QR: '微信实名认证',
        PASSED_WAIT_CONFIG: '微信商户绑定'
      };
      return titleMap[this.wxRealnameDisplayStage] || '微信实名认证';
    },
    wxRealnameSectionStatusText() {
      return this.wxRealnameInfo?.realnameDisplayText || this.wxRealnameInfo?.realnameStatusText || '';
    },
    wxRealnameSectionActionTip() {
      return this.wxRealnameInfo?.realnameDisplayActionTip || this.wxRealnameInfo?.realnameActionTip || '';
    },
    wxRealnameDisplayStatusClass() {
      const stage = this.wxRealnameDisplayStage;
      if (stage === 'FAILED') return 'status-error';
      if (stage === 'LEGALPERSON_QR' || stage === 'CONTACT_QR' || stage === 'AUTH_QR' || stage === 'FREEZED_QR' || stage === 'FROZEN') return 'status-warning';
      if (stage === 'AUDITING' || stage === 'PROCESSING' || stage === 'PASSED_WAIT_CONFIG') return 'status-info';
      return '';
    },
    // 实名认证图片配置列表
    realnameImageList() {
      if (this.type === 'personal') {
        return [
          { field: 'storeHeaderPic', label: '门头照' },
          { field: 'storeIndoorPic', label: '室内照' },
          { field: 'legalCertFrontPic', label: '身份证正面' },
          { field: 'legalCertBackPic', label: '身份证反面' }
        ];
      }
      // 企业/个体户：只需要身份证照片
      return [
        { field: 'legalCertFrontPic', label: '身份证正面' },
        { field: 'legalCertBackPic', label: '身份证反面' }
      ];
    },
    retryBtnText() {
      if (this.retrySubmitting) return '提交中...';
      if (this.retryProcessing) return '处理中，请勿重复提交';
      return '重新提交实名认证';
    }
  },
  watch: {
    'statusData.wxChannel.realnameImages': {
      immediate: true,
      handler(images) {
        if (images) {
          for (const key in images) {
            if (images[key] && !this.retryImageChanged[key]) {
              this.$set(this.retryImages, key, images[key]);
            }
          }
        }
      }
    }
  },
  onLoad(options) {
    this.initNavBar();
    this.type = options.type || '';
    this.isFirstLoad = true;
    this.loadStatus();
  },
  onShow() {
    // 首次加载由 onLoad 处理，跳过 onShow 的重复请求
    if (this.isFirstLoad) {
      this.isFirstLoad = false;
      return;
    }
    // 页面从后台回来时，重新加载并判断是否需要轮询
    if (this.type && this.statusData) {
      this.loadStatus();
      if (this.retryProcessing && !this.retryRefreshTimer) {
        this.startRetryStatusRefresh();
      }
    }
  },
  onUnload() {
    this.stopPolling();
    this.stopRetryStatusRefresh();
  },
  onHide() {
    this.stopPolling();
    this.stopRetryStatusRefresh();
  },
  methods: {
    initNavBar() {
      const systemInfo = uni.getSystemInfoSync();
      this.statusBarHeight = systemInfo.statusBarHeight || 0;
    },

    handleBack() {
      uni.navigateBack();
    },

    // 判断是否为微信实名认证待扫码展示阶段
    isWxNeedScanStage(displayStage) {
      return ['LEGALPERSON_QR', 'CONTACT_QR', 'AUTH_QR', 'FREEZED_QR'].includes(displayStage);
    },

    // 合并状态数据：同一待扫码阶段若新响应暂时缺少二维码URL，或二维码内容未变，则保留旧二维码，避免闪烁
    mergeStatusDataWithStableQrcode(newData, oldData) {
      if (!newData || !oldData) {
        return newData;
      }

      const oldWxChannel = oldData.wxChannel;
      const newWxChannel = newData.wxChannel;

      const oldHasQrcode = oldWxChannel
        && this.isWxNeedScanStage(oldWxChannel.realnameDisplayStage)
        && oldWxChannel.realnameQrcodeUrl;

      const oldStage = oldWxChannel?.realnameDisplayStage;
      const newStage = newWxChannel?.realnameDisplayStage;
      const oldHash = oldWxChannel?.realnameQrcodeHash;
      const newHash = newWxChannel?.realnameQrcodeHash;

      const newStillNeedScan = newData.overallStatus === 'REALNAME_PENDING'
        && newWxChannel
        && this.isWxNeedScanStage(newStage);

      const newMissingQrcodeUrl = newWxChannel && !newWxChannel.realnameQrcodeUrl;
      const sameStageSameHash = oldStage
        && oldStage === newStage
        && oldHash
        && newHash
        && oldHash === newHash;

      if (oldHasQrcode && newStillNeedScan && (newMissingQrcodeUrl || sameStageSameHash)) {
        newData.wxChannel = Object.assign({}, newWxChannel, {
          needScanQrcode: true,
          realnameQrcodeUrl: oldWxChannel.realnameQrcodeUrl,
          realnameQrcodeHash: newHash || oldHash
        });
      }

      return newData;
    },

    // 加载状态
    async loadStatus() {
      if (!this.statusData) {
        this.loading = true;
      }
      try {
        const merchantType = this.type.toUpperCase();
        const res = await this.$get(`/merchant/onboard/userStatus?type=${merchantType}`, {}, { showLoading: false });
        if (res && res.data) {
          const oldStatus = this.statusData?.overallStatus;
          const mergedData = this.mergeStatusDataWithStableQrcode(res.data, this.statusData);
          this.statusData = mergedData;
          console.log('状态数据:', this.statusData);

          // 状态发生变化时提示用户
          if (oldStatus && oldStatus !== mergedData.overallStatus) {
            uni.showToast({
              title: '状态已更新',
              icon: 'none',
              duration: 1500
            });
          }

          if (this.retryProcessing && this.shouldStopRetryProcessing()) {
            this.retryProcessing = false;
            this.stopRetryStatusRefresh();
          }

          // 加载完成后判断是否需要启动轮询
          if (this.needAutoPolling() && !this.pollTimer) {
            this.startPolling();
          }
          // 如果状态不再需要轮询，停止轮询
          if (!this.needAutoPolling() && this.pollTimer) {
            this.stopPolling();
          }
        }
      } catch (e) {
        console.log('获取状态失败:', e);
        if (!this.statusData) {
          uni.showToast({
            title: '获取状态失败',
            icon: 'none'
          });
        }
      } finally {
        this.loading = false;
      }
    },

    // 刷新状态
    async refreshStatus() {
      uni.showLoading({ title: '刷新中...' });
      await this.loadStatus();
      uni.hideLoading();
      uni.showToast({
        title: '已刷新',
        icon: 'success'
      });
    },

    // 重新编辑
    editAgain() {
      if (this.type === 'personal') {
        uni.redirectTo({
          url: '/subpages/maincertification/SubmitMaterialsPersonal?edit=true'
        });
      } else {
        uni.redirectTo({
          url: `/subpages/maincertification/SubmitMaterials?type=${this.type}&edit=true`
        });
      }
    },

    // 开通业务
    async openBusi() {
      uni.showLoading({ title: '提交中...' });
      try {
        const merchantType = this.type.toUpperCase();
        const res = await this.$post(`/merchant/onboard/openBusiByType?type=${merchantType}`);
        if (res && res.code === 200) {
          uni.showToast({
            title: '提交成功',
            icon: 'success'
          });
          // 刷新状态
          setTimeout(() => {
            this.loadStatus();
          }, 1500);
        } else {
          uni.showToast({
            title: res?.message || '开通失败',
            icon: 'none'
          });
        }
      } catch (e) {
        console.log('开通业务失败:', e);
        uni.showToast({
          title: '开通失败',
          icon: 'none'
        });
      } finally {
        uni.hideLoading();
      }
    },

    async retryWxConfig() {
      uni.showLoading({ title: '重新绑定中...' });
      try {
        const merchantType = this.type.toUpperCase();
        const res = await this.$post(
          `/merchant/onboard/retryWxMerchantConfig?type=${merchantType}`,
          {},
          { showError: false, resolveOnBusinessError: true }
        );
        if (res && res.code === 200) {
          uni.showToast({
            title: '已重新提交',
            icon: 'success'
          });
          setTimeout(() => {
            this.loadStatus();
          }, 1000);
        } else {
          uni.showToast({
            title: (res && res.message) || '重新绑定商户失败，请稍后重试',
            icon: 'none',
            duration: 3000
          });
        }
      } catch (e) {
        console.log('重新绑定商户失败:', e);
        uni.showToast({
          title: (e && e.message) || '网络异常，请稍后重试',
          icon: 'none',
          duration: 3000
        });
      } finally {
        uni.hideLoading();
      }
    },

    // 去申请
    goApply() {
      if (this.type === 'personal') {
        uni.redirectTo({
          url: '/subpages/maincertification/SubmitMaterialsPersonal'
        });
      } else {
        uni.redirectTo({
          url: `/subpages/maincertification/SubmitMaterials?type=${this.type}`
        });
      }
    },

    // 预览二维码
    previewQrcode() {
      if (this.wxRealnameInfo?.realnameQrcodeUrl) {
        uni.previewImage({
          current: this.wxRealnameInfo.realnameQrcodeUrl,
          urls: [this.wxRealnameInfo.realnameQrcodeUrl]
        });
      }
    },

    // 长按保存二维码
    saveQrcode() {
      const url = this.wxRealnameInfo?.realnameQrcodeUrl;
      if (!url) return;

      uni.showLoading({ title: '保存中...' });

      // 先下载图片到本地临时路径
      uni.downloadFile({
        url: url,
        success: (downloadRes) => {
          if (downloadRes.statusCode === 200) {
            // 保存到相册
            uni.saveImageToPhotosAlbum({
              filePath: downloadRes.tempFilePath,
              success: () => {
                uni.hideLoading();
                uni.showToast({
                  title: '已保存到相册',
                  icon: 'success'
                });
              },
              fail: (err) => {
                uni.hideLoading();
                console.log('保存失败:', err);
                // 可能是用户拒绝了相册权限
                if (err.errMsg.includes('auth deny') || err.errMsg.includes('authorize')) {
                  uni.showModal({
                    title: '提示',
                    content: '需要您授权保存到相册',
                    confirmText: '去设置',
                    success: (res) => {
                      if (res.confirm) {
                        uni.openSetting();
                      }
                    }
                  });
                } else {
                  uni.showToast({
                    title: '保存失败',
                    icon: 'none'
                  });
                }
              }
            });
          } else {
            uni.hideLoading();
            uni.showToast({
              title: '下载失败',
              icon: 'none'
            });
          }
        },
        fail: () => {
          uni.hideLoading();
          uni.showToast({
            title: '下载失败',
            icon: 'none'
          });
        }
      });
    },

    // 判断是否需要自动轮询（处于过渡状态）
    needAutoPolling() {
      const status = this.statusData?.overallStatus;
      if (!status) return false;
      const manualActionStatuses = [
        'SUCCESS',
        'ONBOARD_REJECTED',
        'SUBMIT_FAILED',
        'SUPPLEMENTING',
        'BUSI_FAILED',
        'CHANNEL_FAILED',
        'REALNAME_FAILED',
        'WX_CONFIG_FAILED',
        'FROZEN'
      ];
      return !manualActionStatuses.includes(status);
    },

    // 手动触发微信实名认证
    triggerWxRealNameAuth() {
      if (!this.statusData?.huifuId) {
        uni.showToast({ title: '商户信息不完整', icon: 'none' });
        return;
      }
      this.retryLoading = true;
      this.$get(`/merchant/onboard/wxRealNameAuth?huifuId=${this.statusData.huifuId}`).then(res => {
        if (res.code === 200) {
          uni.showToast({ title: '提交成功，请等待处理', icon: 'success' });
          setTimeout(() => {
            this.loadStatus();
          }, 1500);
        } else {
          uni.showToast({ title: res.message || '提交失败', icon: 'none' });
          // 失败后刷新状态，此时后端已保存错误信息，页面会切换到"提交失败"展示
          setTimeout(() => {
            this.loadStatus();
          }, 1500);
        }
      }).catch(() => {
        uni.showToast({ title: '网络错误', icon: 'none' });
      }).finally(() => {
        this.retryLoading = false;
      });
    },

    // 选择图片（替换某张图）
    chooseImage(field) {
      uni.chooseImage({
        count: 1,
        sizeType: ['compressed'],
        sourceType: ['album', 'camera'],
        success: (res) => {
          const tempFilePath = res.tempFilePaths[0];
          const ext = tempFilePath.split('.').pop().toLowerCase();
          if (!['jpg', 'jpeg', 'bmp', 'png'].includes(ext)) {
            uni.showToast({ title: '仅支持JPG、BMP、PNG格式', icon: 'none' });
            return;
          }
          const fileSize = res.tempFiles[0].size;
          if (fileSize > 2 * 1024 * 1024) {
            uni.showToast({ title: '图片不能超过2M', icon: 'none' });
            return;
          }
          this.uploadRetryImage(field, tempFilePath);
        }
      });
    },

    // 上传图片到服务器
    uploadRetryImage(field, filePath) {
      uni.showLoading({ title: '上传中...' });
      uni.uploadFile({
        url: this.$baseUrl + '/local-file/upload',
        filePath: filePath,
        name: 'file',
        formData: {
          path: 'pictures'
        },
        header: { 'Authorization': uni.getStorageSync('token') },
        success: (res) => {
          try {
            const response = JSON.parse(res.data);
            if (res.statusCode === 200 && response && response.success === true && response.data) {
              this.$set(this.retryImages, field, response.data.fileUrl || response.data.filePath);
              this.$set(this.retryImageChanged, field, true);
            } else {
              uni.showToast({ title: response.message || '上传失败', icon: 'none' });
            }
          } catch (error) {
            uni.showToast({ title: '上传响应格式错误', icon: 'none' });
          }
        },
        fail: () => {
          uni.showToast({ title: '上传失败', icon: 'none' });
        },
        complete: () => {
          uni.hideLoading();
        }
      });
    },

    // 重新提交实名认证
    async retryRealNameAuth() {
      if (this.retrySubmitting || this.retryProcessing) {
        return;
      }

      this.retrySubmitting = true;
      this.retryProcessing = false;

      try {
        const res = await this.$post('/merchant/onboard/retryWxRealNameAuth', {
          merchantType: this.type.toUpperCase(),
          ...this.retryImages
        });

        if (res.code === 200) {
          for (const key in this.retryImageChanged) {
            this.$set(this.retryImageChanged, key, false);
          }

          this.retrySubmitting = false;
          this.retryProcessing = true;

          uni.showToast({ title: '提交成功', icon: 'success' });
          this.startRetryStatusRefresh();
        } else {
          this.retrySubmitting = false;
          this.retryProcessing = false;
          uni.showToast({ title: res.message || '提交失败', icon: 'none' });
        }
      } catch (err) {
        this.retrySubmitting = false;
        this.retryProcessing = false;
        const msg = (err && err.message) || '网络错误';
        uni.showToast({ title: msg, icon: 'none' });
      }
    },

    startRetryStatusRefresh() {
      this.stopRetryStatusRefresh();
      this.retryRefreshCount = 0;

      const refresh = async () => {
        this.retryRefreshCount += 1;

        await this.loadStatus();

        if (this.shouldStopRetryProcessing()) {
          this.retryProcessing = false;
          this.stopRetryStatusRefresh();
          return;
        }

        if (this.retryRefreshCount >= this.retryRefreshMaxCount) {
          this.stopRetryStatusRefresh();
          return;
        }

        this.retryRefreshTimer = setTimeout(refresh, 2000);
      };

      this.retryRefreshTimer = setTimeout(refresh, 1500);
    },

    stopRetryStatusRefresh() {
      if (this.retryRefreshTimer) {
        clearTimeout(this.retryRefreshTimer);
        this.retryRefreshTimer = null;
      }
    },

    shouldStopRetryProcessing() {
      const stage = this.wxRealnameDisplayStage;
      if (this.wxRealnameShowQrcode) {
        return true;
      }
      if (stage && stage !== 'FAILED' && stage !== 'PROCESSING') {
        return true;
      }
      if (this.wxRealnameRetryVisible && this.wxRealnameSectionStatusText === '提交失败') {
        return true;
      }

      return false;
    },

    // 启动自动轮询
    startPolling() {
      this.stopPolling(); // 先清除已有定时器
      this.pollTimer = setInterval(async () => {
        await this.loadStatus();
      }, this.pollInterval);
    },

    // 停止轮询
    stopPolling() {
      if (this.pollTimer) {
        clearInterval(this.pollTimer);
        this.pollTimer = null;
      }
    }
  }
};
</script>

<style lang="scss" scoped>
.container {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
}

.nav-bar {
  background-color: transparent;
}

.nav-content {
  display: flex;
  align-items: center;
  padding: 20rpx 30rpx;
  position: relative;
}

.back-btn {
  padding: 10rpx;
}

.nav-title {
  flex: 1;
  text-align: center;
  font-size: 36rpx;
  font-weight: bold;
  color: #333;
  margin-right: 65rpx;
}

// 加载中
.loading-container {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 60vh;

  .loading-text {
    margin-top: 20rpx;
    color: #999;
    font-size: 28rpx;
  }
}

// 主内容区
.status-content {
  padding: 20rpx 30rpx;
  padding-bottom: 200rpx;
}

// 卡片通用样式
.status-card,
.steps-card,
.channels-card,
.detail-card,
.info-card {
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx;
  margin-bottom: 20rpx;
}

.card-title {
  font-size: 30rpx;
  font-weight: bold;
  color: #333;
  margin-bottom: 24rpx;
}

// 自动刷新提示
.auto-refresh-tip {
  text-align: center;
  font-size: 24rpx;
  color: #1890ff;
  padding: 10rpx 0 20rpx;
}

// 状态卡片
.status-card {
  display: flex;
  align-items: center;

  .status-icon {
    width: 100rpx;
    height: 100rpx;
    border-radius: 50%;
    display: flex;
    justify-content: center;
    align-items: center;
    margin-right: 24rpx;
  }

  .icon-bg-green { background-color: #f6ffed; }
  .icon-bg-blue { background-color: #e6f7ff; }
  .icon-bg-orange { background-color: #fff7e6; }
  .icon-bg-red { background-color: #fff2f0; }
  .icon-bg-gray { background-color: #f5f5f5; }

  .status-info {
    flex: 1;
  }

  .status-title {
    font-size: 36rpx;
    font-weight: bold;
    margin-bottom: 10rpx;
  }

  .status-tip {
    font-size: 26rpx;
    color: #666;
    line-height: 1.5;
    word-break: break-all;
  }
}

// 步骤进度
.steps-container {
  display: flex;
  justify-content: space-between;
}

.step-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  flex: 1;

  .step-indicator {
    display: flex;
    align-items: center;
    width: 100%;
    position: relative;
  }

  .step-dot {
    width: 44rpx;
    height: 44rpx;
    border-radius: 50%;
    display: flex;
    justify-content: center;
    align-items: center;
    background-color: #e8e8e8;
    color: #999;
    font-size: 24rpx;
    z-index: 1;
    margin: 0 auto;
  }

  .step-line {
    position: absolute;
    left: 50%;
    right: -50%;
    top: 50%;
    height: 4rpx;
    background-color: #e8e8e8;
    transform: translateY(-50%);
  }

  .step-name {
    font-size: 24rpx;
    color: #999;
    margin-top: 12rpx;
    text-align: center;
  }

  &:last-child .step-line {
    display: none;
  }
}

// 步骤状态样式
.step-completed {
  .step-dot {
    background-color: #52c41a;
    color: #fff;
  }
  .step-line {
    background-color: #52c41a;
  }
  .step-name {
    color: #52c41a;
  }
}

.step-processing {
  .step-dot {
    background-color: #1890ff;
    color: #fff;
  }
  .step-name {
    color: #1890ff;
  }
}

.step-failed {
  .step-dot {
    background-color: #ff4d4f;
    color: #fff;
  }
  .step-name {
    color: #ff4d4f;
  }
}

// 渠道列表
.channel-list {
  .channel-item {
    display: flex;
    justify-content: space-between;
    align-items: center;
    padding: 20rpx 0;
    border-bottom: 1rpx solid #f0f0f0;

    &:last-child {
      border-bottom: none;
    }
  }

  .channel-name {
    font-size: 28rpx;
    color: #333;
  }

  .channel-status {
    font-size: 26rpx;
  }
}

// 微信实名认证区域
.wx-realname-section {
  margin-top: 20rpx;

  .realname-divider {
    height: 1rpx;
    background-color: #f0f0f0;
    margin-bottom: 24rpx;
  }

  .realname-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 16rpx;
  }

  .realname-title {
    font-size: 28rpx;
    font-weight: bold;
    color: #333;
  }

  .realname-status {
    font-size: 26rpx;
    padding: 4rpx 16rpx;
    border-radius: 20rpx;

    &.status-success {
      background-color: #f6ffed;
      color: #52c41a;
    }

    &.status-warning {
      background-color: #fff7e6;
      color: #fa8c16;
    }

    &.status-error {
      background-color: #fff2f0;
      color: #ff4d4f;
    }

    &.status-info {
      background-color: #e6f7ff;
      color: #1890ff;
    }
  }

  .realname-tip {
    font-size: 26rpx;
    color: #666;
    line-height: 1.6;
    margin-bottom: 20rpx;
  }

  .qrcode-container {
    display: flex;
    flex-direction: column;
    align-items: center;
    padding: 30rpx 0;
    background-color: #fafafa;
    border-radius: 12rpx;
  }

  .qrcode-image {
    width: 400rpx;
    height: 400rpx;
    border-radius: 8rpx;
    background-color: #fff;
  }

  .qrcode-tip {
    margin-top: 16rpx;
    font-size: 24rpx;
    color: #999;
  }

  .realname-error-tip {
    font-size: 26rpx;
    color: #ff4d4f;
    line-height: 1.6;
    margin-bottom: 20rpx;
    padding: 16rpx;
    background-color: #fff2f0;
    border-radius: 8rpx;
    word-break: break-all;
  }

  .retry-upload-section {
    margin-top: 20rpx;

    .retry-title {
      font-size: 26rpx;
      color: #666;
      margin-bottom: 20rpx;
    }

    .upload-grid {
      display: flex;
      flex-wrap: wrap;
      gap: 20rpx;
    }

    .upload-item {
      width: calc(50% - 10rpx);

      .upload-label {
        font-size: 24rpx;
        color: #666;
        margin-bottom: 10rpx;
        display: block;
      }
    }

    .upload-box {
      width: 100%;
      height: 200rpx;
      border: 2rpx dashed #d9d9d9;
      border-radius: 8rpx;
      position: relative;
      overflow: hidden;
      display: flex;
      justify-content: center;
      align-items: center;
    }

    .upload-preview {
      width: 100%;
      height: 100%;
    }

    .upload-placeholder {
      display: flex;
      flex-direction: column;
      align-items: center;
      justify-content: center;

      .placeholder-text {
        font-size: 22rpx;
        color: #ccc;
        margin-top: 8rpx;
      }
    }

    .replace-badge {
      position: absolute;
      top: 0;
      right: 0;
      background-color: rgba(0, 0, 0, 0.5);
      padding: 4rpx 12rpx;
      border-radius: 0 0 0 8rpx;

      .replace-text {
        font-size: 20rpx;
        color: #fff;
      }
    }

    .retry-feedback-box {
      margin-top: 24rpx;
      padding: 20rpx 24rpx;
      background: #e6f7ff;
      border: 1rpx solid #91d5ff;
      border-radius: 12rpx;
    }

    .retry-feedback-title {
      font-size: 26rpx;
      font-weight: 600;
      color: #0958d9;
      margin-bottom: 8rpx;
    }

    .retry-feedback-text {
      font-size: 24rpx;
      color: #666;
      line-height: 1.6;
    }

    .retry-btn {
      margin-top: 30rpx;
      height: 80rpx;
      line-height: 80rpx;
      background-color: #1890ff;
      color: #fff;
      font-size: 28rpx;
      border-radius: 40rpx;
      text-align: center;

      &[disabled] {
        background-color: #91caff;
        color: #fff;
      }
    }
  }
}

// 详细信息
.detail-item {
  margin-bottom: 16rpx;

  &:last-child {
    margin-bottom: 0;
  }

  .detail-label {
    font-size: 26rpx;
    color: #999;
  }

  .detail-value {
    font-size: 26rpx;
    color: #333;

    &.error {
      color: #ff4d4f;
    }
  }
}

// 商户信息
.info-item {
  display: flex;
  justify-content: space-between;
  padding: 16rpx 0;
  border-bottom: 1rpx solid #f0f0f0;

  &:last-child {
    border-bottom: none;
  }

  .info-label {
    font-size: 28rpx;
    color: #999;
  }

  .info-value {
    font-size: 28rpx;
    color: #333;
  }
}

// 操作按钮
.action-buttons {
  position: fixed;
  bottom: 0;
  left: 0;
  right: 0;
  padding: 20rpx 30rpx;
  background-color: #fff;
  box-shadow: 0 -2rpx 10rpx rgba(0, 0, 0, 0.05);
  display: flex;
  gap: 20rpx;
}

.action-btn {
  flex: 1;
  height: 88rpx;
  line-height: 88rpx;
  font-size: 30rpx;
  border-radius: 44rpx;
  text-align: center;

  &.primary {
    background-color: #1890ff;
    color: #fff;
  }

  &.secondary {
    background-color: #f5f5f5;
    color: #666;
  }
}

// 空状态
.empty-container {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  height: 60vh;
  padding: 0 60rpx;

  .empty-text {
    font-size: 30rpx;
    color: #999;
    margin-bottom: 40rpx;
  }

  .action-btn {
    width: 400rpx;
  }
}
</style>
