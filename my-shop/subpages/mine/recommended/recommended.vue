<template>
  <scroll-view scroll-y :style="{ height: '100vh', background: '#ffffff' }"
    @scrolltolower="handleScrollToLower"
    :refresher-enabled="_refresherEnabled"
    <!-- #ifdef APP-PLUS -->
    :refresher-default-style="_appRefreshStyle"
    <!-- #endif -->
    :refresher-triggered="refreshTriggered"
    @refresherrefresh="onScrollViewRefresh">
  <!-- #ifdef APP-PLUS -->
  <view v-if="refreshTriggered" class="app-refresh-indicator">
    <view class="app-refresh-dot"></view>
    <view class="app-refresh-dot"></view>
    <view class="app-refresh-dot"></view>
  </view>
  <!-- #endif -->
  <view class="recommend-container">
     <view class="recommend-top">
            <view class="recommend-top-title">邀请好友领好礼</view>
             <view class="recommend-top-dis">
                <text>好友注册成功立享好礼</text>
            </view>
     </view>
     <view class="recommend-centon">
        <view  class="recommend-centon-top">
             <text class="recommend-centon-top-text">邀请好友</text>
        </view>
       
         <view class="recommend-centon-qr-code">
            <image v-if="qrcodeUrl && !qrcodeError" :src="qrcodeUrl" mode="aspectFit" class="qrcode-image" @error="handleQrcodeError"></image>
            <view v-else class="qrcode-placeholder" @click="generateQRCode">
                <text>{{ qrcodeError ? '加载失败，点击重试' : '二维码生成中...' }}</text>
            </view>
         </view>
         <view class="recommend-centon-button">
              <!-- #ifdef MP-WEIXIN -->
              <button class="button-item button-item-color1" open-type="share">分享到微信</button>
              <!-- #endif -->
              <!-- #ifndef MP-WEIXIN -->
              <view class="button-item button-item-color1" @click="handleShareToWechat">分享到微信</view>
              <!-- #endif -->
              <view class="button-item button-item-color2" @click="saveToAlbum">保存到相册</view>
         </view>

         <!-- 推荐短链 -->
         <view class="recommend-link" v-if="referralLink">
            <text class="link-label">推荐链接：</text>
            <text class="link-text" selectable>{{ referralLink }}</text>
            <view class="link-copy-btn" @click="copyLink">复制</view>
         </view>

         <!-- <button class="nav-item" open-type="share" style="margin-left: 20rpx;">
                <image src="/static/yonghu/11.png" mode="aspectFit" class="nav-icon"></image>
                <text class="fs22 col8f">分享</text>
		</button> -->
     </view>

     <!-- #ifdef APP-PLUS -->
     <!-- 邀请码区域：分佣绑定 + 关注绑定 -->
     <view class="invite-code-card">
        <view class="invite-section">
            <view class="invite-section-title">填写邀请码</view>
            <view class="invite-input-row">
                <input class="invite-input" type="text" v-model="inviteCode" placeholder="请输入好友的邀请码" maxlength="32" />
                <view class="invite-bind-btn" @click="bindInviteCode">绑定</view>
            </view>
            <view class="invite-section-tip">输入好友分享的邀请码，即可完成分佣绑定</view>
        </view>
        <view class="invite-section">
            <view class="invite-section-title">我的关注码</view>
            <view class="follow-qrcode-row">
                <image v-if="followQrcodeUrl" :src="followQrcodeUrl" mode="aspectFit" class="follow-qrcode-image"></image>
                <view v-else class="follow-qrcode-placeholder"><text>生成中...</text></view>
                <view class="follow-qrcode-actions">
                    <view class="follow-action-btn" @click="saveFollowQrcode">保存到相册</view>
                    <view class="follow-action-btn scan" @click="scanFollowQrcode">扫一扫关注</view>
                </view>
            </view>
            <view class="invite-section-tip">好友扫码关注你，即完成关注绑定</view>
        </view>
     </view>
     <!-- #endif -->

     <view class="recommend-bottom-card">
     <view class="recommend-statistics">
        <view>
            <view class="recommend-statistics-title">累计客户(人)</view>
            <view class="recommend-statistics-dis">{{ referralStats.totalCustomers }}</view>
        </view>
        <view>
             <view class="recommend-statistics-title">累计收益(元)</view>
            <view class="recommend-statistics-dis">{{ referralStats.totalEarnings }}</view>
        </view>
     </view>

        <view class="recommend-tabs">
            <view class="tab-item" :class="{ active: activeTab === 'customers' }" @click="switchTab('customers')">我的客户</view>
            <view class="tab-item" :class="{ active: activeTab === 'earnings' }" @click="switchTab('earnings')">收益明细</view>
        </view>

        <!-- 我的客户列表 -->
        <view v-if="activeTab === 'customers'" class="list-container">
                <view v-if="customerList.length === 0 && !customerLoading" class="empty-tip">暂无客户数据</view>
                <view v-for="(item, index) in customerList" :key="index" class="list-item">
                    <view class="item-avatar">
                        <image :src="item.avatar || '/static/default-avatar.png'" mode="aspectFill" @error="onAvatarError($event, item)"></image>
                    </view>
                    <view class="item-info">
                        <view class="item-name">{{ item.nickname || '用户' + item.userId }}</view>
                        <view class="item-time">注册时间：{{ item.registerTime }}</view>
                    </view>
                </view>
                <view class="load-more" v-if="customerList.length > 0">
                    <text v-if="customerLoading">加载中...</text>
                    <text v-else-if="customerNoMore">没有更多了</text>
                </view>
            </view>
        </view>

        <!-- 收益明细列表 -->
        <view v-if="activeTab === 'earnings'" class="list-container">
                <view v-if="earningsList.length === 0 && !earningsLoading" class="empty-tip">暂无收益数据</view>
                <view v-for="(item, index) in earningsList" :key="index" class="list-item earnings-item">
                    <view class="item-avatar">
                        <image :src="item.avatar || '/static/default-avatar.png'" mode="aspectFill" @error="onAvatarError($event, item)"></image>
                    </view>
                    <view class="item-info">
                        <view class="item-name">{{ item.description }}</view>
                        <view class="item-time">{{ formatTime(item.createTime) }}</view>
                    </view>
                    <view class="item-amount" :class="{ positive: item.amount > 0 }">
                        {{ item.amount > 0 ? '+' : '' }}{{ item.amount }}元
                    </view>
                </view>
                <view class="load-more" v-if="earningsList.length > 0">
                    <text v-if="earningsLoading">加载中...</text>
                    <text v-else-if="earningsNoMore">没有更多了</text>
                </view>
            </view>
        </view>
    </view>

    <!-- 温馨提示弹窗 -->
    <view v-if="showTipModal" class="tip-modal-mask" @click="closeTipModal">
      <view class="tip-modal-content" @click.stop>
        <view class="tip-modal-header">
          <text class="tip-modal-title">温馨提示</text>
        </view>
        <view class="tip-modal-body">
          <text class="tip-modal-text">{{ tipContent }}</text>
        </view>
        <view class="tip-modal-footer">
          <view class="tip-modal-btn" @click="closeTipModal">我知道了</view>
        </view>
      </view>
    </view>

  </view>
  </scroll-view>
</template>

<script>
import baseURL, { uploadUrl, wsUrl } from '@/utils/BaseUrl';
import { appendRefCode, shareMiniProgramToWeChatFriend } from '@/utils/shareUtil.js';
import { loadShareConfig, getShareTitle } from '@/utils/shareConfig.js';
import { getWebSocketService } from '@/utils/websocket.js';

export default {
  data() {
    return {
      showTipModal: false,
      tipContent: '邀请好友注册成功后，您将获得相应的奖励，快去邀请吧！',
      localUserInfo: null,
      referralStats: {
        totalCustomers: 0,
        totalEarnings: 0
      },
      activeTab: 'customers',
      customerList: [],
      customerPage: 1,
      customerPageSize: 20,
      customerNoMore: false,
      customerLoading: false,
      earningsList: [],
      earningsPage: 1,
      earningsPageSize: 20,
      earningsNoMore: false,
      earningsLoading: false,
      qrcodeUrl: '',
      qrcodeError: false,
      referralLink: '',
      inviteCode: '',
      followQrcodeUrl: '',
      unsubscribeReferral: null,
      unsubscribeWsConnect: null,
      unsubscribeWsDisconnect: null,
      pollTimer: null
    }
  },
  onLoad() {
    this.localUserInfo = uni.getStorageSync('userInfo') || {};
    this.generateQRCode();
    this.loadTipConfig();
    // 预取分享配置（管理端可配），供同步的 onShareAppMessage 使用
    loadShareConfig((url, params, options) => this.$get(url, params, options));
  },
  onShow() {
    this.loadReferralLink();
    this.loadReferralStats();
    this.startReferralWatch();
    // #ifdef APP-PLUS
    this.loadFollowQrcode();
    // #endif
    // 首次加载客户列表
    if (this.customerList.length === 0) {
      this.loadCustomerList();
    }
  },
  onHide() {
    this.stopReferralWatch();
  },
  onUnload() {
    this.stopReferralWatch();
  },
  onShareAppMessage() {
    return {
      title: getShareTitle({ fallbackTitle: '邀请好友领好礼' }),
      path: appendRefCode('/pages/index/index'),
      imageUrl: 'https://qaw.wwyxc.xyz/api/files/images/public/invite-share-cover.png'
    }
  },
  methods: {
    // 启动监听：优先WebSocket，失败则降级为轮询
    startReferralWatch() {
      this.stopReferralWatch();
      const ws = getWebSocketService();
      if (!ws) {
        this.startPolling();
        return;
      }
      // 尝试连接并订阅
      if (!ws.isConnected) {
        ws.connect(wsUrl);
      }
      this.unsubscribeReferral = ws.subscribe('/queue/referral-new', (message) => {
        console.log('收到新用户绑定通知:', message);
        this.loadReferralStats();
      });
      // 监听连接状态变化
      this.unsubscribeWsConnect = ws.onConnect(() => {
        // WebSocket连上了，停止轮询
        this.stopPolling();
        console.log('[推荐页] WebSocket已连接，停止轮询');
      });
      this.unsubscribeWsDisconnect = ws.onDisconnect(() => {
        // WebSocket断开了，启动轮询兜底
        this.startPolling();
        console.log('[推荐页] WebSocket断开，启动轮询兜底');
      });
      // 当前未连接则先启动轮询
      if (!ws.isConnected) {
        this.startPolling();
      }
    },
    stopReferralWatch() {
      if (this.unsubscribeReferral) {
        this.unsubscribeReferral();
        this.unsubscribeReferral = null;
      }
      if (this.unsubscribeWsConnect) {
        this.unsubscribeWsConnect();
        this.unsubscribeWsConnect = null;
      }
      if (this.unsubscribeWsDisconnect) {
        this.unsubscribeWsDisconnect();
        this.unsubscribeWsDisconnect = null;
      }
      this.stopPolling();
    },
    startPolling() {
      this.stopPolling();
      this.pollTimer = setInterval(() => {
        this.loadReferralStats();
      }, 3000);
    },
    stopPolling() {
      if (this.pollTimer) {
        clearInterval(this.pollTimer);
        this.pollTimer = null;
      }
    },
    formatTime(dateTime) {
      if (!dateTime) return '';
      const str = String(dateTime);
      if (str.includes('T')) {
        return str.replace('T', ' ').substring(0, 19);
      }
      return str.substring(0, 19);
    },
    closeTipModal() {
      this.showTipModal = false
    },
    openTipModal() {
      this.showTipModal = true
    },
    // 下拉刷新入口（全局 mixin onScrollViewRefresh 调用）
    async refreshData() {
      if (this.activeTab === 'customers') {
        this.customerPage = 1;
        this.customerNoMore = false;
        this.customerList = [];
        return this.loadCustomerList();
      } else {
        this.earningsPage = 1;
        this.earningsNoMore = false;
        this.earningsList = [];
        return this.loadEarningsList();
      }
    },
    // 页面级滚动触底加载更多
    handleScrollToLower() {
      if (this.activeTab === 'customers') {
        this.loadMoreCustomers();
      } else {
        this.loadMoreEarnings();
      }
    },
    // 切换 Tab
    switchTab(tab) {
      this.activeTab = tab;
      if (tab === 'customers' && this.customerList.length === 0) {
        this.customerPage = 1;
        this.customerNoMore = false;
        this.loadCustomerList();
      }
      if (tab === 'earnings' && this.earningsList.length === 0) {
        this.earningsPage = 1;
        this.earningsNoMore = false;
        this.loadEarningsList();
      }
    },
    normalizeAvatar(v) {
      if (!v) return '';
      const raw = String(v).trim();
      if (!raw) return '';
      if (raw.startsWith('/static/')) return raw;
      if (raw.startsWith('data:image/')) return raw;
      return this.normalizeFileUrl(raw);
    },
    onAvatarError(e, item) {
      if (item) {
        item._avatarError = true;
        const idx = this.customerList.indexOf(item);
        if (idx >= 0) {
          this.$set(this.customerList, idx, { ...item, _avatarError: true });
        }
        const eidx = this.earningsList.indexOf(item);
        if (eidx >= 0) {
          this.$set(this.earningsList, eidx, { ...item, _avatarError: true });
        }
      }
    },
    // URL规范化处理（参照ShareModal逻辑）
    normalizeFileUrl(v) {
      if (!v) return '';
      const raw = String(v).trim();
      if (!raw) return '';
      // base64 直接返回
      if (raw.startsWith('data:image/')) return raw;
      // http转https，去掉8000端口
      const toHttps = (u) => {
        let out = String(u || '').trim();
        out = out.replace(/^http:\/\//i, 'https://');
        out = out.replace(/^(https:\/\/[^\/:]+):8000(\/|$)/i, '$1$2');
        return out;
      };
      // 已经是完整URL
      if (/^https?:\/\//i.test(raw)) return toHttps(raw);
      // 本地静态资源
      if (raw.startsWith('/static/')) return raw;
      // 去掉各种路径前缀
      let path = raw;
      path = path.replace(/^\/api\/files\/?/i, '');
      path = path.replace(/^api\/files\/?/i, '');
      path = path.replace(/^\/files\/?/i, '');
      path = path.replace(/^files\/?/i, '');
      path = path.replace(/^\/uploads\/?/i, '');
      path = path.replace(/^uploads\/?/i, '');
      path = path.replace(/^\/+/, '');
      // 拼接uploadUrl（直接使用env配置的地址，不强制转HTTPS，兼容本地开发环境）
      const baseRaw = String(uploadUrl || '').endsWith('/') ? String(uploadUrl || '') : `${String(uploadUrl || '')}/`;
      return `${baseRaw}${path}`;
    },
    // 生成小程序码（从后端生成）
    generateQRCode() {
      this.qrcodeError = false;
      uni.showLoading({ title: '生成中...' });
      this.$get('/commission/referral-qrcode', {}, { showLoading: false }).then(res => {
        uni.hideLoading();
        if (res && res.code === 200 && res.data) {
          let qrcodePath = res.data.qrcodeUrl || '';
          if (qrcodePath) {
            this.qrcodeUrl = this.normalizeFileUrl(qrcodePath);
            console.log('二维码原始路径:', qrcodePath);
            console.log('二维码完整URL:', this.qrcodeUrl);
          } else {
            this.qrcodeError = true;
            uni.showToast({ title: '二维码生成失败', icon: 'none' });
          }
        } else {
          this.qrcodeError = true;
          uni.showToast({ title: res.msg || '生成失败', icon: 'none' });
        }
      }).catch(err => {
        uni.hideLoading();
        this.qrcodeError = true;
        console.log('生成推荐小程序码失败', err);
        uni.showToast({ title: '生成失败', icon: 'none' });
      });
    },
    // 二维码图片加载失败
    handleQrcodeError() {
      console.log('二维码图片加载失败，URL:', this.qrcodeUrl);
      this.qrcodeError = true;
    },
    // 保存到相册
    saveToAlbum() {
      this.saveImageToAlbumByUrl(this.qrcodeUrl);
    },
    // 保存关注二维码到相册
    saveFollowQrcode() {
      this.saveImageToAlbumByUrl(this.followQrcodeUrl);
    },
    // 通用：下载网络图片并保存到相册（含权限引导）
    saveImageToAlbumByUrl(url) {
      if (!url) {
        uni.showToast({ title: '图片未生成', icon: 'none' });
        return;
      }

      uni.showLoading({ title: '保存中...' });

      // 先下载图片
      uni.downloadFile({
        url: url,
        success: (downloadRes) => {
          if (downloadRes.statusCode === 200) {
            // 保存到相册
            uni.saveImageToPhotosAlbum({
              filePath: downloadRes.tempFilePath,
              success: () => {
                uni.hideLoading();
                uni.showToast({ title: '保存成功', icon: 'success' });
              },
              fail: (err) => {
                uni.hideLoading();
                console.log('保存失败', err);
                if (err.errMsg && err.errMsg.indexOf('auth deny') !== -1) {
                  uni.showModal({
                    title: '提示',
                    content: '需要您授权保存相册权限',
                    confirmText: '去设置',
                    success: (modalRes) => {
                      if (modalRes.confirm) {
                        uni.openSetting();
                      }
                    }
                  });
                } else {
                  uni.showToast({ title: '保存失败', icon: 'none' });
                }
              }
            });
          } else {
            uni.hideLoading();
            uni.showToast({ title: '下载失败', icon: 'none' });
          }
        },
        fail: () => {
          uni.hideLoading();
          uni.showToast({ title: '下载失败', icon: 'none' });
        }
      });
    },
    // 获取推荐统计数据（仅统计数字，客户列表走独立分页接口）
    loadReferralStats() {
      this.$get('/commission/referral-stats', {}, { showLoading: false }).then(res => {
        if (res && res.code === 200) {
          this.referralStats = {
            totalCustomers: res.data.totalReferralCount || 0,
            totalEarnings: res.data.totalCommission || 0
          };
        }
      }).catch(err => {
        console.log('获取推荐统计失败', err);
      });
    },
    // 获取我的客户列表（独立分页接口）
    loadCustomerList() {
      if (this.customerLoading || this.customerNoMore) return;
      this.customerLoading = true;
      this.$get('/commission/referral-list', { page: this.customerPage, size: this.customerPageSize }, { showLoading: false }).then(res => {
        if (res && res.code === 200 && res.data) {
          const list = res.data.items || [];
          const formatted = list.map(item => ({
            userId: item.userId,
            nickname: item.nickname,
            avatar: this.normalizeAvatar(item.avatar || item.avatarName || ''),
            registerTime: item.bindTime
          }));
          if (this.customerPage === 1) {
            this.customerList = formatted;
          } else {
            this.customerList = [...this.customerList, ...formatted];
          }
          if (list.length < this.customerPageSize) {
            this.customerNoMore = true;
          }
        }
      }).catch(err => {
        console.log('获取客户列表失败', err);
      }).finally(() => {
        this.customerLoading = false;
      });
    },
    // 加载更多客户
    loadMoreCustomers() {
      if (this.customerLoading || this.customerNoMore) return;
      this.customerPage++;
      this.loadCustomerList();
    },
    // 获取收益明细列表（适配后端接口路径）
    loadEarningsList() {
      if (this.earningsLoading || this.earningsNoMore) return;
      this.earningsLoading = true;
      this.$get('/commission/earnings', { page: this.earningsPage, size: this.earningsPageSize }, { showLoading: false }).then(res => {
        if (res && res.code === 200 && res.data) {
          const list = res.data.items || [];
          const formatted = list.map(item => ({
            description: item.sourceTypeDesc || item.commissionTypeDesc || '佣金收入',
            amount: item.commissionAmount || 0,
            createTime: item.createTime || '',
            avatar: this.normalizeAvatar(item.sourceUserAvatar || item.avatar || item.avatarName || '')
          }));
          if (this.earningsPage === 1) {
            this.earningsList = formatted;
          } else {
            this.earningsList = [...this.earningsList, ...formatted];
          }
          if (list.length < this.earningsPageSize) {
            this.earningsNoMore = true;
          }
        }
      }).catch(err => {
        console.log('获取收益明细失败', err);
      }).finally(() => {
        this.earningsLoading = false;
      });
    },
    // 加载更多收益明细
    loadMoreEarnings() {
      if (this.earningsLoading || this.earningsNoMore) return;
      this.earningsPage++;
      this.loadEarningsList();
    },
    // 获取推荐链接
    loadReferralLink() {
      this.referralLink = '';
      this.$get('/commission/referral-code', {}, { showLoading: false }).then(res => {
        if (res && res.code === 200 && res.data) {
          this.referralLink = res.data.referralLink || '';
        }
      }).catch(err => {
        console.log('获取推荐链接失败', err);
      });
    },
    // 分享到微信（APP 发小程序卡片，H5 复制/系统分享）
    handleShareToWechat() {
      const shareTitle = '邀请好友领好礼';
      const shareDesc = '好友注册成功立享好礼';
      const shareImageUrl = 'https://qaw.wwyxc.xyz/api/files/images/public/invite-share-cover.png';

      // #ifdef APP-PLUS || APP
      shareMiniProgramToWeChatFriend({
        title: shareTitle,
        summary: shareDesc,
        imageUrl: shareImageUrl,
        path: appendRefCode('/pages/index/index')
      }).catch(() => {});
      // #endif

      // #ifdef H5
      this.h5ShareInvite(shareTitle, shareDesc);
      // #endif
    },

    // H5 端分享邀请（Web Share API + 降级复制链接）
    async h5ShareInvite(title, desc) {
      const shareUrl = this.referralLink;

      if (navigator.share) {
        try {
          await navigator.share({
            title: title,
            text: desc,
            url: shareUrl,
          });
          uni.showToast({ title: '分享成功', icon: 'success' });
        } catch (err) {
          if (err.name !== 'AbortError') {
            console.error('Web Share 失败:', err);
            this.copyInviteLink(shareUrl);
          }
        }
      } else {
        this.copyInviteLink(shareUrl);
      }
    },

    // H5 降级：复制邀请链接
    copyInviteLink(url) {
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

    // 复制推荐链接
    copyLink() {
      if (!this.referralLink) return;
      uni.setClipboardData({
        data: this.referralLink,
        success: () => {
          uni.showToast({ title: '链接已复制', icon: 'success' });
        }
      });
    },
    // 填写邀请码完成分佣绑定
    bindInviteCode() {
      const code = String(this.inviteCode || '').trim();
      if (!code) {
        uni.showToast({ title: '请输入邀请码', icon: 'none' });
        return;
      }
      uni.showLoading({ title: '绑定中...', mask: true });
      this.$post('/commission/bind-referrer', {
        referralCode: code,
        bindSource: 4
      }, { showLoading: false, showError: false }).then(res => {
        uni.hideLoading();
        if (res && res.code === 200) {
          this.inviteCode = '';
          uni.showToast({ title: '绑定成功', icon: 'success' });
          this.loadReferralStats();
        } else {
          uni.showToast({ title: (res && (res.msg || res.message)) || '绑定失败', icon: 'none' });
        }
      }).catch(err => {
        uni.hideLoading();
        uni.showToast({ title: (err && err.message) || '绑定失败', icon: 'none' });
      });
    },
    // 获取我的关注二维码
    loadFollowQrcode() {
      this.$get('/user/qrcode/follow', {}, { showLoading: false, showError: false }).then(res => {
        if (res && res.code === 200 && res.data && res.data.qrCodeUrl) {
          this.followQrcodeUrl = this.normalizeFileUrl(res.data.qrCodeUrl);
        }
      }).catch(() => {});
    },
    // 扫好友关注码完成关注绑定
    scanFollowQrcode() {
      uni.scanCode({
        onlyFromCamera: false,
        success: (scanRes) => {
          const scene = String((scanRes && scanRes.result) || '').trim();
          if (!scene) {
            uni.showToast({ title: '未识别到关注码', icon: 'none' });
            return;
          }
          this.$get('/user/qrcode/follow/parse', { scene }, { showLoading: false, showError: false }).then(parseRes => {
            const data = (parseRes && parseRes.code === 200 && parseRes.data) || {};
            const targetUserId = data.userId || data.followingId || data.targetUserId;
            if (!targetUserId) {
              uni.showToast({ title: '无效的关注码', icon: 'none' });
              return;
            }
            return this.$post(`/user/follow/${targetUserId}/yes`, {}, { showLoading: false, showError: false }).then(followRes => {
              if (followRes && followRes.code === 200) {
                uni.showToast({ title: '关注成功', icon: 'success' });
              } else {
                uni.showToast({ title: (followRes && (followRes.msg || followRes.message)) || '关注失败', icon: 'none' });
              }
            });
          }).catch(err => {
            uni.showToast({ title: (err && err.message) || '识别关注码失败', icon: 'none' });
          });
        }
      });
    },
    // 获取弹窗配置
    loadTipConfig() {
      this.$get('/commission/commission-rules', {}, { showLoading: false }).then(res => {
        if (res && res.code === 200 && res.data) {
          // 从返回数据中读取弹窗配置
          const data = res.data;
          const tipEnabled = data.tipEnabled !== undefined ? data.tipEnabled : false;
          const tipContent = data.tipContent || '';
          if (tipEnabled && tipContent) {
            this.tipContent = tipContent;
            this.showTipModal = true;
          }
        }
      }).catch(err => {
        console.log('获取弹窗配置失败', err);
      });
    }
  }
}
</script>

<style lang="scss" scoped>
.recommend-container {
  padding: 24rpx;
  padding-bottom: 100rpx;
  background: linear-gradient(rgba(0, 67, 255, 0.5098) 0%, white 50%);
  box-sizing: border-box;
  min-height: 100vh;
}

.recommend-top{
    width: 100%;
    margin-top: 80rpx;
        height: 250rpx;
    .recommend-top-title{
        font-size: 80rpx;
        font-weight: 900;
        font-style: italic;
        color: #fff;
        text-align: center;
    }
    .recommend-top-dis{
        margin: auto;
        text-align: center;
        margin-top: 30rpx;
        text{
            font-size: 28rpx;
            padding: 10rpx 40rpx;
            background: rgba(236, 236, 236, 0.2314);
            color: #fff;
            font-weight: 500;
            border-radius: 100vh;
        }
    }
}
.recommend-centon{
     background: #fff;
    padding: 0rpx 20rpx 40rpx 20rpx;
    border-radius: 40rpx;
    display: block;
    .recommend-centon-top{
        padding: 30rpx 10rpx 10rpx 10rpx;

        margin-top: 20rpx;
        clear: both;
        display: block;
        .recommend-centon-top-text{
            font-size: 32rpx;
            font-weight: 800;
            color: #3779F4;
            padding-bottom: 20rpx;
            border-bottom: 10rpx solid #3779F4;
        }
    }
    .recommend-centon-qr-code{
         display: flex;
         width: 100%;
         height: 420rpx;
         margin: auto;
         justify-content: center;
         align-items: center;
         .qrcode-image {
            width: 360rpx;
            height: 360rpx;
         }
         .qrcode-placeholder {
            width: 360rpx;
            height: 360rpx;
            display: flex;
            align-items: center;
            justify-content: center;
            background: #f5f7fa;
            border-radius: 16rpx;
            text {
              font-size: 26rpx;
              color: #999;
            }
         }
    }


    .recommend-centon-button{
        display: flex;
        justify-content: center;
        align-items: center;
        gap: 30rpx;
        padding: 20rpx;
        margin-top: 20rpx;
        .button-item{
            flex: none;
            padding: 24rpx 40rpx;
            border-radius: 44rpx;
            color: #fff;
            font-weight: 500;
            font-size: 28rpx;
            border: none;
            line-height: 1;
            text-align: center;
            margin: 0;
            &::after {
              border: none;
            }
        }
        button.button-item {
            background: transparent;
        }
        .button-item-color1{  background: linear-gradient(to right, #85a8e8, #3779F4) !important; }
        .button-item-color2{  background: linear-gradient(to right, #e8af6c, #ff8a00);}
    }

    .recommend-link {
        display: flex;
        align-items: center;
        padding: 20rpx;
        margin-top: 20rpx;
        background: #f5f7fa;
        border-radius: 12rpx;

        .link-label {
            font-size: 24rpx;
            color: #666;
            white-space: nowrap;
        }
        .link-text {
            flex: 1;
            font-size: 24rpx;
            color: #3779F4;
            overflow: hidden;
            text-overflow: ellipsis;
            white-space: nowrap;
            margin: 0 10rpx;
        }
        .link-copy-btn {
            font-size: 24rpx;
            color: #fff;
            background: #3779F4;
            padding: 8rpx 24rpx;
            border-radius: 20rpx;
            white-space: nowrap;
        }
    }

}

.recommend-bottom-card {
    background: #fff;
    border-radius: 20rpx;
    margin-top: 30rpx;
    padding: 30rpx 20rpx;
}

.recommend-statistics{
    display: flex;
    justify-content: space-around;
    text-align: center;
    padding-bottom: 30rpx;
    border-bottom: 1rpx solid #f0f0f0;
    .recommend-statistics-title{
        font-size: 26rpx;
        color: #666;
    }
    .recommend-statistics-dis{
        font-size: 48rpx;
        font-weight: bold;
        color: #ff4d4f;
        margin-top: 10rpx;
    }

}

/* 邀请码区域（APP）：分佣绑定 + 关注绑定 */
.invite-code-card {
    background: #fff;
    border-radius: 20rpx;
    margin-top: 30rpx;
    padding: 30rpx 20rpx;

    .invite-section {
        padding: 20rpx 0;

        & + .invite-section {
            border-top: 1rpx solid #f0f0f0;
        }
    }

    .invite-section-title {
        font-size: 30rpx;
        font-weight: 800;
        color: #3779F4;
        margin-bottom: 20rpx;
    }

    .invite-input-row {
        display: flex;
        align-items: center;
        gap: 20rpx;
    }

    .invite-input {
        flex: 1;
        height: 72rpx;
        background: #f5f7fa;
        border-radius: 12rpx;
        padding: 0 24rpx;
        font-size: 28rpx;
        color: #333;
    }

    .invite-bind-btn {
        flex: none;
        padding: 0 40rpx;
        height: 72rpx;
        line-height: 72rpx;
        border-radius: 36rpx;
        background: linear-gradient(to right, #85a8e8, #3779F4);
        color: #fff;
        font-size: 28rpx;
        font-weight: 500;
    }

    .invite-section-tip {
        margin-top: 16rpx;
        font-size: 24rpx;
        color: #999;
    }

    .follow-qrcode-row {
        display: flex;
        align-items: center;
        gap: 30rpx;
    }

    .follow-qrcode-image {
        width: 200rpx;
        height: 200rpx;
        background: #f5f7fa;
        border-radius: 12rpx;
    }

    .follow-qrcode-placeholder {
        width: 200rpx;
        height: 200rpx;
        display: flex;
        align-items: center;
        justify-content: center;
        background: #f5f7fa;
        border-radius: 12rpx;

        text {
            font-size: 24rpx;
            color: #999;
        }
    }

    .follow-qrcode-actions {
        flex: 1;
        display: flex;
        flex-direction: column;
        gap: 20rpx;
    }

    .follow-action-btn {
        height: 68rpx;
        line-height: 68rpx;
        text-align: center;
        border-radius: 34rpx;
        background: #f5f7fa;
        color: #3779F4;
        font-size: 26rpx;

        &.scan {
            background: linear-gradient(to right, #85a8e8, #3779F4);
            color: #fff;
        }
    }
}

/* 温馨提示弹窗 */
.tip-modal-mask {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background-color: rgba(0, 0, 0, 0.5);
  display: flex;
  align-items: center;
  justify-content: center;
  z-index: 9999;
}

.tip-modal-content {
  background-color: #fff;
  border-radius: 20rpx;
  width: 560rpx;
  overflow: hidden;
}

.tip-modal-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 30rpx;
  border-bottom: 1rpx solid #f0f0f0;
}

.tip-modal-title {
  font-size: 32rpx;
  font-weight: bold;
  color: #333;
  text-align: center;
  width: 100%;
}

.tip-modal-close {
  font-size: 48rpx;
  color: #999;
  line-height: 1;
}

.tip-modal-body {
  padding: 40rpx 30rpx;
}

.tip-modal-text {
  font-size: 28rpx;
  color: #666;
  line-height: 1.6;
}

.tip-modal-footer {
  padding: 20rpx 30rpx 30rpx;
}

.tip-modal-btn {
  color: #3779F4;
  text-align: center;
  padding: 24rpx 0;
  border-radius: 44rpx;
  font-size: 30rpx;
  font-weight: bold;
}

/* 推荐列表区域 */
.recommend-dis {
  padding: 20rpx 0 0 0;
}

.recommend-tabs {
  display: flex;
  margin-top: 30rpx;
  padding-top: 20rpx;
  gap: 40rpx;
}

.tab-item {
  padding: 16rpx 0;
  font-size: 28rpx;
  color: #666;
  position: relative;

  &.active {
    color: #3779F4;
    font-weight: bold;

    &::after {
      content: '';
      position: absolute;
      bottom: 0;
      left: 0;
      width: 100%;
      height: 4rpx;
      background: #3779F4;
      border-radius: 2rpx;
    }
  }
}

.list-container {
  min-height: 200rpx;
}

.load-more {
  text-align: center;
  padding: 30rpx;
  font-size: 26rpx;
  color: #999;
}

.empty-tip {
  text-align: center;
  color: #999;
  font-size: 26rpx;
  padding: 60rpx 0;
}

.list-item {
  display: flex;
  align-items: center;
  padding: 24rpx 0;
  border-bottom: 1rpx solid #f5f5f5;

  &:last-child {
    border-bottom: none;
  }
}

.item-avatar {
  width: 80rpx;
  height: 80rpx;
  border-radius: 50%;
  overflow: hidden;
  margin-right: 20rpx;

  image {
    width: 100%;
    height: 100%;
  }
}

.item-info {
  flex: 1;
}

.item-name {
  font-size: 28rpx;
  color: #333;
  margin-bottom: 8rpx;
}

.item-time {
  font-size: 24rpx;
  color: #999;
}

.earnings-item {
  justify-content: space-between;
}

.item-amount {
  font-size: 32rpx;
  color: #ff4d4f;
  font-weight: bold;

  &.positive {
    color: #52c41a;
  }
}
</style>
