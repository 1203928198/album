<template>
  <view class="container">
    <!-- 顶部标签切换 -->
    <view class="tab-header">
      <view class="tab-item" :class="{ active: activeTab === 'qrcode' }" @click="activeTab = 'qrcode'">
        <image src="https://qaw.wwyxc.xyz/api/files/images/public/erweima.png" class="tab-icon"
               :class="{ 'tab-icon-active': activeTab === 'qrcode' }" mode="aspectFit"></image>
        <text>二维码</text>
      </view>
      <view class="tab-item" :class="{ active: activeTab === 'mini' }" @click="activeTab = 'mini'">
        <u-icon name="star-fill" size="32" :color="activeTab === 'mini' ? '#fff' : '#999'"></u-icon>
        <text>小程序码</text>
      </view>
      <view class="tab-item" :class="{ active: activeTab === 'pay' }" @click="activeTab = 'pay'">
        <image src="../static/wechat.png" class="tab-icon" :class="{ 'tab-icon-active': activeTab === 'pay' }"
               mode="aspectFit"></image>
        <text>收款码</text>
      </view>
    </view>

    <!-- 用户信息区域：头像 + 名称 -->
    <view class="user-info-section">
      <image v-if="hasDisplayUserAvatar" :src="displayUserAvatar" class="user-avatar" mode="aspectFill"></image>
      <view v-else class="user-avatar user-avatar-placeholder"></view>
      <text class="user-name">{{ displayUserName }}</text>
    </view>

    <!-- 引导文案 -->
    <view class="guide-text">
      <text>以后新品都发在微微云相册啦</text>
      <text>关注我，上新不迷路</text>
      <text>朋友圈素材一键拿~</text>
    </view>

    <!-- 二维码海报 -->
    <view class="poster-wrap">
      <!-- 背景图片 -->
      <image class="poster-bg" src="https://qaw.wwyxc.xyz/api/files/images/public/55.jpg" mode="aspectFit"></image>
      <!-- 海报卡片 -->
      <view class="poster-card">
        <!-- 上半部分：蓝色渐变背景 -->
        <view class="poster-top">
          <!-- 标题区域 -->
          <view class="poster-header">
            <text class="poster-title">我的相册·小程序码</text>
            <text class="poster-desc">长按即可进入，实时查款搜图</text>
            <text class="poster-desc">素材照片视频，批量下载发圈出货</text>
          </view>
          <!-- 头像 - 位于渐变和白色区域交界处 -->
          <view class="avatar-wrapper">
            <image v-if="hasDisplayUserAvatar" :src="displayUserAvatar" class="poster-avatar" mode="aspectFill">
            </image>
            <view v-else class="poster-avatar poster-avatar-placeholder"></view>
          </view>
        </view>

        <!-- 下半部分：白色背景 -->
        <view class="poster-bottom">
          <!-- 昵称 -->
          <text class="poster-nickname">{{ displayUserName }}</text>

          <!-- 二维码区域 -->
          <view class="poster-qrcode-wrap">
            <image v-if="qrCodeUrl && !qrCodeLoading && !qrCodeError" :src="qrCodeUrl" class="poster-qrcode"
                   mode="aspectFit" @load="handleQrCodeLoad" @error="handleQrCodeError"></image>
            <view v-else class="poster-qrcode-placeholder"
                  @click="qrCodeError ? generateQrCode(true) : null">
              <text>{{ qrCodeError ? '二维码加载失败，点击重试' : '二维码生成中...' }}</text>
            </view>
          </view>

          <!-- 底部提示 -->
          <view class="poster-tip">
            <image class="poster-tip-icon" src="https://qaw.wwyxc.xyz/api/files/images/public/weixin.png"
                   mode="aspectFit"></image>
            <text>长按识别小程序码</text>
          </view>
        </view>
      </view>
    </view>

    <!-- 底部一键转发按钮 -->
    <view class="bottom-action first-action">
      <view class="share-btn" @tap="showSharePanel('poster')">
        一键转发
      </view>
    </view>

    <!-- 第二个用户信息区域：头像 + 名称 -->
    <view class="user-info-section second-section">
      <image v-if="hasDisplayUserAvatar" :src="displayUserAvatar" class="user-avatar" mode="aspectFill"></image>
      <view v-else class="user-avatar user-avatar-placeholder"></view>
      <text class="user-name">{{ displayUserName }}</text>
    </view>

    <!-- 二维码展示 -->
    <view class="qrcode-display">
      <image v-if="qrCodeUrl && !qrCodeLoading && !qrCodeError" :src="qrCodeUrl" class="qrcode-image"
             mode="aspectFit"></image>
      <view v-else class="qrcode-placeholder">
        <text>{{ qrCodeError ? '二维码加载失败' : '二维码生成中...' }}</text>
      </view>
    </view>

    <!-- 第二个一键转发按钮 -->
    <view class="bottom-action">
      <view class="share-btn" @tap="showSharePanel('qrcode')">
        一键转发
      </view>
    </view>

    <!-- 分享面板弹窗 -->
    <view class="share-panel-mask" v-if="sharePanelVisible" @click="hideSharePanel">
      <view class="share-panel" @click.stop>
        <!-- 顶部展示区域 -->
        <view class="share-panel-header">
          <!-- 海报模式：显示背景+海报卡片 -->
          <view v-if="shareMode === 'poster'" class="share-poster-preview">
            <image class="share-poster-bg" src="https://qaw.wwyxc.xyz/api/files/images/public/55.jpg"
                   mode="aspectFill"></image>
            <view class="share-poster-card">
              <!-- 上半部分：蓝色渐变背景 -->
              <view class="poster-top">
                <!-- 标题区域 -->
                <view class="poster-header">
                  <text class="poster-title">我的相册·小程序码</text>
                  <text class="poster-desc">长按即可进入，实时查款搜图</text>
                  <text class="poster-desc">素材照片视频，批量下载发圈出货</text>
                </view>
                <!-- 头像 - 位于渐变和白色区域交界处 -->
                <view class="avatar-wrapper">
                  <image v-if="hasDisplayUserAvatar" :src="displayUserAvatar" class="poster-avatar"
                         mode="aspectFill"></image>
                  <view v-else class="poster-avatar poster-avatar-placeholder"></view>
                </view>
              </view>

              <!-- 下半部分：白色背景 -->
              <view class="poster-bottom">
                <!-- 昵称 -->
                <text class="poster-nickname">{{ displayUserName }}</text>

                <!-- 二维码区域 -->
                <view class="poster-qrcode-wrap">
                  <image v-if="qrCodeUrl && !qrCodeLoading && !qrCodeError" :src="qrCodeUrl"
                         class="poster-qrcode" mode="aspectFit"></image>
                  <view v-else class="poster-qrcode-placeholder">
                    <text>{{ qrCodeError ? '二维码加载失败' : '二维码生成中...' }}</text>
                  </view>
                </view>

                <!-- 底部提示 -->
                <view class="poster-tip">
                  <image class="poster-tip-icon"
                         src="https://qaw.wwyxc.xyz/api/files/images/public/weixin.png" mode="aspectFit">
                  </image>
                  <text>长按识别小程序码</text>
                </view>
              </view>
            </view>
          </view>

          <!-- 二维码模式：只显示纯二维码 -->
          <view v-else class="share-qrcode-card">
            <view class="share-card-qrcode-wrap">
              <image v-if="qrCodeUrl && !qrCodeLoading && !qrCodeError" :src="qrCodeUrl"
                     class="share-card-qrcode" mode="aspectFit"></image>
              <view v-else class="share-card-qrcode-placeholder">
                <text>{{ qrCodeError ? '加载失败' : '加载中...' }}</text>
              </view>
            </view>
          </view>
        </view>

        <!-- 分享选项 -->
        <view class="share-options">
          <view class="share-options-title">分享到</view>
          <view class="share-options-grid">

            <view class="share-option-item" @click="shareImageToFriend">
              <view class="share-option-icon wechat">
                <u-icon name="weixin-fill" color="#fff" size="48"></u-icon>
              </view>
              <text class="share-option-text">微信好友</text>
            </view>
            <view class="share-option-item" @click="shareToTimeline">
              <view class="share-option-icon moments">
                <u-icon name="share" color="#fff" size="44"></u-icon>
              </view>
              <text class="share-option-text">朋友圈</text>
            </view>

            <view class="share-option-item" @click="addToWechatFavorite">
              <view class="share-option-icon favorite">
                <u-icon name="heart-fill" color="#fff" size="44"></u-icon>
              </view>
              <text class="share-option-text">微信收藏</text>
            </view>

            <view class="share-option-item" @click="copyMiniProgramLink">
              <view class="share-option-icon link">
                <u-icon name="attach" color="#fff" size="44"></u-icon>
              </view>
              <text class="share-option-text">小程序链接</text>
            </view>

            <button class="share-option-item" @click="shareShop">
              <view class="share-option-icon album-link">
                <text class="icon-text"></text>
              </view>
              <text class="share-option-text">相册链接</text>
            </button>

            <view class="share-option-item" @click="saveToPhone">
              <view class="share-option-icon save">
                <u-icon name="download" color="#fff" size="44"></u-icon>
              </view>
              <text class="share-option-text">保存到手机</text>
            </view>
          </view>
        </view>

        <!-- 取消按钮 -->
        <view class="share-panel-cancel" @click="hideSharePanel">
          <text>取消</text>
        </view>
      </view>
    </view>

    <!-- 海报组件（隐藏，用于保存海报） -->
    <ShareModal ref="shareModal" :userInfo="userInfo" :stats="shareStats" :products="shareProductImages"/>

    <!-- 分享弹窗：延迟挂载，避免 FLOW_CREATE_NODE 渲染错误 -->
    <ShareModal v-if="shareModalReady" ref="shareModalM" :userInfo="userInfo" :stats="shareStatss"
                :products="shareProductImagess"/>

    <!-- 隐藏的canvas容器 -->
    <view style="position: fixed; left: -1000px; top: -1000px; width: 1px; height: 1px; overflow: hidden;">
      <canvas type="2d" id="sharePosterCanvas" style="width: 750px; height: 1200px;"></canvas>
    </view>
  </view>
</template>

<script>
import ShareModal from "@/components/ShareModal/ShareModal.vue";
import {
  uploadUrl
} from '@/utils/BaseUrl';

export default {
  components: {
    ShareModal
  },
  data() {
    const cachedUserInfo = uni.getStorageSync('userInfo') || {};
    let initialAvatar = cachedUserInfo.userAvatar || cachedUserInfo.avatarUrl || cachedUserInfo.avatar || '';
    if (!initialAvatar && cachedUserInfo.avatarName) {
      initialAvatar = `${uploadUrl}${String(cachedUserInfo.avatarName).replace(/\/uploads\//g, '')}`;
    }
    return {
      activeTab: 'mini',
      userInfo: {
        ...cachedUserInfo,
        userAvatar: initialAvatar || ''
      },
      generatedQrCode: '',
      qrCodeLoading: false,
      qrCodeError: false,
      qrCodeRetryCount: 0,
      sharePanelVisible: false,
      shareMode: 'qrcode', // 'poster' 或 'qrcode'
      userId: '',
      shareProductImagesRemote: [],
      shareModalReady: false, // 延迟挂载，避免 FLOW 渲染错误
      headerOptions: [{
        icon: "https://qaw.wwyxc.xyz/api/files/images/public/index-icon-1.png",
        count: 0, // 修改：从API加载
        unit: "位",
        title: "我的粉丝",
        bg: `linear-gradient(to right top, #e16a49, #e88152)`,
      },
        {
          icon: "https://qaw.wwyxc.xyz/api/files/images/public/index-icon-2.png",
          count: 0, // 修改：从API加载
          unit: "件",
          title: "今日动态",
          bg: `linear-gradient(to right top, #34a461, #50ba7a)`,
        },
        {
          icon: "https://qaw.wwyxc.xyz/api/files/images/public/index-icon-3.png",
          count: 0, // 修改：从API加载
          unit: "件",
          title: "全部动态",
          bg: `linear-gradient(to right top, #3475f5, #3c7df6)`,
        },
      ],
      shopVisitCount: 0,
      dynamicList: [],
    }
  },
  computed: {
    hasDisplayUserAvatar() {
      return !!this.displayUserAvatar;
    },
    displayUserAvatar() {
      return (this.userInfo && this.userInfo.userAvatar) || '';
    },
    displayUserName() {
      return (this.userInfo && (this.userInfo.nickname || this.userInfo.userName || this.userInfo.username)) || '用户';
    },
    shareStats() {
      return {
        newCount: 0,
        hotCount: 0
      };
      s
    },
    shareStatss() {
      return {
        newCount: this.headerOptions[2] ? this.headerOptions[2].count : 0,
        hotCount: this.shopVisitCount || 0
      };
    },
    shareProductImages() {
      return [];
    },
    shareProductImagess() {
      if (
          this.shareProductImagesRemote &&
          this.shareProductImagesRemote.length
      ) {
        return this.shareProductImagesRemote.slice(0, 6);
      }
      if (!this.dynamicList || !this.dynamicList.length) return [];

      const toDisplayUrl = (v) => {
        if (!v) return "";
        const raw = String(v).trim();
        if (/^https?:\/\//i.test(raw)) return raw;
        if (raw.startsWith("/static/")) return raw;
        let path = raw;
        path = path.replace(/^\/api\/files\//i, "");
        path = path.replace(/^api\/files\//i, "");
        path = path.replace(/^\/files\//i, "");
        path = path.replace(/^files\//i, "");
        path = path.replace(/^\/uploads\//i, "");
        path = path.replace(/^uploads\//i, "");
        path = path.replace(/^\/+/, "");
        return `${uploadUrl}${path}`;
      };

      // 检查URL是否为视频
      const isVideoUrl = (url) => {
        if (!url) return false;
        const u = String(url).toLowerCase();
        return u.endsWith('.mp4') || u.endsWith('.mov') || u.endsWith('.avi') || u.includes('/video/');
      };

      return this.dynamicList
          .map((item) => {
            const img = item.image || item.imageUrl || item.pic || item.cover;
            if (!img) return "";

            // 如果是视频URL，使用视频封面图替代
            if (isVideoUrl(img)) {
              const raw = String(img).trim();
              // 本地服务器视频：.mp4 -> .jpeg
              if (raw.includes('/api/files/')) {
                return raw.replace(/\.mp4$/i, '.jpeg');
              }
              // 远程视频：使用 imageList 中紧跟视频URL的封面地址
              // 需要获取 imageList 的完整解析
              try {
                const rawImageList = item.imageList;
                if (rawImageList) {
                  // 使用 ProductList 类似的解析逻辑
                  const list = this.parseSpecList ? this.parseSpecList(rawImageList) : [];
                  const idx = list.indexOf(img);
                  if (idx !== -1 && idx + 1 < list.length) {
                    return toDisplayUrl(list[idx + 1]);
                  }
                }
              } catch (e) {
              }
            }
            return img;
          })
          .map((img) => toDisplayUrl(img))
          .filter((img) => img)
          .slice(0, 6);
    },
    qrCodeUrl() {
      if (this.generatedQrCode) return this.generatedQrCode;
      const raw = (this.userInfo && (this.userInfo.shopQrCode || this.userInfo.shop_qr_code)) || '';
      return this.normalizeFileUrl(raw) || '';
    }
  },
  onLoad() {
    this.restoreCachedUserInfo();
    this.info();
  },
  onShow() {
    this.info();
  },
  onReady() {
    this.generateQrCode(true);
    setTimeout(() => {
      this.shareModalReady = true;
    }, 100);
  },
  // 修改：此函数控制微信好友分享卡片的内容
// 在 data 中增加 tempPosterPath: ''

// 修改 onShareAppMessage
  onShareAppMessage(res) {
    return {
      title: `${this.userInfo.nickname || '我'}的相册`,
	  //确保分享路径携带 from=share
      path: `/subpages/user/user?userId=${this.userInfo.userId}&from=share`,
      // 使用预先生成好的海报图片路径
      imageUrl: this.tempPosterPath || this.userInfo.userAvatar || '/static/logo.jpg'
    };
  },
  watch: {
    activeTab(newVal) {
      if (newVal === 'pay') {
		  
		  // 读取支付开通状态
		  this.$get('/merchant/onboard/userStatusAll', {}, {showLoading: false}).then(
        res => {
          if (res.code === 200 && res.success) {

            let isPaymentOpen = false;

            if (res.data) {
              if (res.data.PERSONAL?.steps?.length >= 6 && res.data.PERSONAL?.steps[5]?.status === 'completed' 
                && res.data.PERSONAL?.wxChannel?.status === 'Y'
              ) {
                isPaymentOpen = true;
              }
              if (res.data.INDIVIDUAL?.steps?.length >= 6 && res.data.INDIVIDUAL?.steps[5]?.status === 'completed' 
                && res.data.INDIVIDUAL?.wxChannel?.status === 'Y'
              ) {
                isPaymentOpen = true;
              }
              if (res.data.ENTERPRISE?.steps?.length >= 6 && res.data.ENTERPRISE?.steps[5]?.status === 'completed' 
                && res.data.ENTERPRISE?.wxChannel?.status === 'Y'
              ) {
                isPaymentOpen = true;
              }
            }

            if (isPaymentOpen) {
              uni.navigateTo({
                url: '/subpages/mine/qrcode/paymentQrcode'
              })
            } else {
              uni.showModal({
                title: '提示',
                content: '使用收款码需要先开通在线收款',
                cancelText: '取消',
                confirmText: '去开通',
                confirmColor: '#3576f5',
                success: (res) => {
                  if (res.confirm) {
                    uni.navigateTo({
                      url: '/subpages/maincertification/maincertification'
                    })
                  }
                }
              })
            }
          } else {
            uni.showToast({
              icon: 'none',
              title: '获取支付开通状态失败'
            })
          }
        }).
        catch( e => {
          console.error("获取支付开通状态失败", e)
          uni.showToast({
            icon: 'none',
            title: '获取支付开通状态失败'
          })
        })

        // 重置回 mini
        this.$nextTick(() => {
          this.activeTab = 'mini';
        });
      }
    }
  },
  methods: {
    resolveAvatarUrl(user = {}) {
      if (!user || typeof user !== 'object') return '';
      return user.userAvatar
        || user.avatarUrl
        || user.avatar
        || (user.avatarName ? `${uploadUrl}${String(user.avatarName).replace(/\/uploads\//g, '')}` : '')
        || '';
    },
    restoreCachedUserInfo() {
      const cachedUserInfo = uni.getStorageSync('userInfo') || {};
      if (!cachedUserInfo || typeof cachedUserInfo !== 'object') return;
      this.userInfo = {
        ...this.userInfo,
        ...cachedUserInfo,
        userAvatar: this.resolveAvatarUrl(cachedUserInfo) || this.userInfo.userAvatar || ''
      };
    },
    checkLoginAndShowGuide() {
      const token = uni.getStorageSync('token');

      if (!token) {
        this.showLoginGuide = true;
        this.loginGuideTitle = '请先登录';
        this.loginGuideDesc = '登录后即可继续操作';
        return false;
      }

      return true;
    },
    async shareShop() {
      if (!this.checkLoginAndShowGuide()) return;
      try {
        const userId = this.userId || (this.userInfo ? this.userInfo.userId : '');
        if (userId) {
          const res = await this.$get(`/product/user/${userId}/latest-images`, {
            limit: 6
          }, {
            showLoading: false
          });
          const list = (res && res.data) ? res.data : [];
          const toDisplayUrl = (v) => {
            if (!v) return '';
            const raw = String(v).trim();
            if (/^https?:\/\//i.test(raw)) return raw;
            if (raw.startsWith('/static/')) return raw;
            let path = raw;
            path = path.replace(/^\/api\/files\//i, '');
            path = path.replace(/^api\/files\//i, '');
            path = path.replace(/^\/files\//i, '');
            path = path.replace(/^files\//i, '');
            path = path.replace(/^\/uploads\//i, '');
            path = path.replace(/^uploads\//i, '');
            path = path.replace(/^\/+ /, '');
            return `${uploadUrl}${path}`;
          };
          // 检查URL是否为视频
          const isVideoUrl = (url) => {
            if (!url) return false;
            const u = String(url).toLowerCase();
            return u.endsWith('.mp4') || u.endsWith('.mov') || u.endsWith('.avi') || u.includes('/video/');
          };
          this.shareProductImagesRemote = (Array.isArray(list) ? list : [])
              .map(img => {
                const raw = String(img).trim();
                // 如果是视频URL，使用视频封面图替代
                if (isVideoUrl(raw)) {
                  // 本地服务器视频：.mp4 -> .jpeg
                  if (raw.includes('/api/files/')) {
                    return raw.replace(/\.mp4$/i, '.jpeg');
                  }
                }
                return raw;
              })
              .map(img => toDisplayUrl(img))
              .filter(Boolean)
              .slice(0, 6);
          console.log('this.shareProductImagesRemote',this.shareProductImagesRemote)
        } else {
          this.shareProductImagesRemote = [];
        }
      } catch (e) {
        this.shareProductImagesRemote = [];
      }

      if (this.$refs.shareModalM) this.$refs.shareModalM.open();
    },
    // 实时获取用户信息
    async info() {
      try {
        const data = await this.$get("/user/profile", {}, {
          showLoading: false,
        });
        if (data && data.data) {
          const avatarUrl = this.resolveAvatarUrl(data.data);
          this.userInfo = {
            ...data.data,
            userAvatar: avatarUrl || this.userInfo.userAvatar || ''
          };
          uni.setStorageSync('userInfo', this.userInfo);
        }
      } catch (err) {
        console.error('[qrcodeShare] info error:', err);
      }
    },
    // 绘制圆角矩形辅助函数
    roundRect(ctx, x, y, width, height, radius, fill = true, stroke = false) {
      if (typeof radius === 'number') {
        radius = {
          tl: radius,
          tr: radius,
          br: radius,
          bl: radius
        };
      } else {
        radius = {
          ...{
            tl: 0,
            tr: 0,
            br: 0,
            bl: 0
          },
          ...radius
        };
      }
      ctx.beginPath();
      ctx.moveTo(x + radius.tl, y);
      ctx.lineTo(x + width - radius.tr, y);
      ctx.quadraticCurveTo(x + width, y, x + width, y + radius.tr);
      ctx.lineTo(x + width, y + height - radius.br);
      ctx.quadraticCurveTo(x + width, y + height, x + width - radius.br, y + height);
      ctx.lineTo(x + radius.bl, y + height);
      ctx.quadraticCurveTo(x, y + height, x, y + height - radius.bl);
      ctx.lineTo(x, y + radius.tl);
      ctx.quadraticCurveTo(x, y, x + radius.tl, y);
      ctx.closePath();
      if (fill) {
        ctx.fill();
      }
      if (stroke) {
        ctx.stroke();
      }
    },

    // 下载图片辅助方法
    downloadImage(url) {
      return new Promise((resolve, reject) => {
        if (url.startsWith('/static/')) {
          resolve(url);
        } else {
          uni.downloadFile({
            url: url,
            success: (res) => resolve(res.tempFilePath),
            fail: reject
          });
        }
      });
    },

    onPayCodeClick() {
      uni.showModal({
        title: '收款码功能',
        content: '该功能正在开发中，敬请期待！',
        showCancel: false,
        confirmText: '我知道了'
      });
    },
    normalizeFileUrl(v) {
      if (!v) return '';
      const raw = String(v).trim();
      if (!raw) return '';
      if (raw.startsWith('data:image/')) return raw;
      const toHttps = (u) => {
        let out = String(u || '').trim();
        out = out.replace(/^http:\/\//i, 'https://');
        out = out.replace(/^(https:\/\/[^\/:]+):8000(\/|$)/i, '$1$2');
        return out;
      };
      if (/^https?:\/\//i.test(raw)) return toHttps(raw);
      if (raw.startsWith('/static/')) return raw;
      let path = raw;
      path = path.replace(/^\/api\/files\/?/i, '');
      path = path.replace(/^api\/files\/?/i, '');
      path = path.replace(/^\/files\/?/i, '');
      path = path.replace(/^files\/?/i, '');
      path = path.replace(/^\/uploads\/?/i, '');
      path = path.replace(/^uploads\/?/i, '');
      path = path.replace(/^\/+/, '');
      const baseRaw = String(uploadUrl || '').endsWith('/') ? String(uploadUrl || '') :
          `${String(uploadUrl || '')}/`;
      return `${baseRaw}${path}`;
    },
    handleQrCodeLoad() {
      this.qrCodeLoading = false;
      this.qrCodeError = false;
    },
    handleQrCodeError() {
      this.qrCodeLoading = false;
      this.qrCodeError = true;
      if (this.qrCodeRetryCount >= 1) return;
      this.qrCodeRetryCount += 1;
      setTimeout(() => this.generateQrCode(true), 400);
    },
    async generateQrCode(force = false) {
      if (this.qrCodeLoading) return;
      if (!force && this.generatedQrCode && !this.qrCodeError) return;
      this.qrCodeLoading = true;
      this.qrCodeError = false;
      try {
        try {
          const referralRes = await this.$get('/commission/referral-qrcode/page', {
            page: 'subpages/user/user'
          }, {
            showLoading: false
          });
          if (referralRes && referralRes.code === 200 && referralRes.data && referralRes.data
              .qrcodeUrl) {
            this.generatedQrCode = this.normalizeFileUrl(referralRes.data.qrcodeUrl);
            return;
          }
        } catch (e) {
        }
        const fxUserId = uni.getStorageSync('id') || '';
        const qrParams = fxUserId ? {
          fxUserId
        } : {};
        const resBase64 = await this.$post('/shop/generate-qrcode/base64', qrParams, {
          showLoading: false
        });
        if (resBase64 && resBase64.data) {
          this.generatedQrCode = String(resBase64.data || '').trim();
          return;
        }
        const res = await this.$post('/shop/generate-qrcode', qrParams, {
          showLoading: false
        });
        if (res && res.data) {
          this.generatedQrCode = this.normalizeFileUrl(res.data) || res.data;
        } else {
          this.qrCodeError = true;
        }
      } catch (e) {
        this.qrCodeError = true;
      } finally {
        this.qrCodeLoading = false;
      }
    },
    showSharePanel(mode = 'qrcode') {
      this.shareMode = mode;
      this.sharePanelVisible = true;
    },
    hideSharePanel() {
      this.sharePanelVisible = false;
    },
    shareToTimeline() {
      uni.showToast({
        title: '请保存图片后分享到朋友圈',
        icon: 'none'
      });
    },
    async shareToQQ() {
      // #ifdef MP-WEIXIN
      try {
        await this.saveToPhone();
        setTimeout(() => {
          uni.showModal({
            title: '分享到QQ好友',
            content: '图片已保存到相册！请打开QQ，选择好友，从相册发送这张图片即可',
            confirmText: '我知道了',
            showCancel: false
          });
        }, 500);
      } catch (e) {
        uni.showToast({title: '保存失败，请重试', icon: 'none'});
      }
      // #endif

      // #ifdef APP-PLUS
      // App环境才使用uni.share API
      uni.share({
        provider: 'qq',
        type: 0,
        title: `${this.userInfo.nickname || '我'}的相册`,
        summary: '扫码进入我的相册，看款选款直观，素材批量转存',
        imageUrl: this.qrCodeUrl || this.userInfo.userAvatar || '',
        success: () => {
          uni.showToast({title: '分享成功', icon: 'success'});
          this.hideSharePanel();
        },
        fail: (err) => {
          console.error('QQ分享失败:', err);
          // 如果分享失败，也尝试保存图片
          uni.showModal({
            title: '分享失败',
            content: '是否保存图片到相册，然后手动分享？',
            confirmText: '保存图片',
            cancelText: '取消',
            success: (res) => {
              if (res.confirm) {
                this.saveToPhone();
              }
            }
          });
        }
      });
      // #endif
    },
    async shareToQZone() {
      // #ifdef MP-WEIXIN
      // 微信小程序不支持直接分享到QQ空间，引导用户保存图片后手动分享
      try {
        // 先保存图片
        await this.saveToPhone();
        // 保存成功后显示引导
        setTimeout(() => {
          uni.showModal({
            title: '分享到QQ空间',
            content: '图片已保存到相册！请打开QQ空间，发布说说时从相册选择这张图片即可',
            confirmText: '我知道了',
            showCancel: false
          });
        }, 500);
      } catch (e) {
        uni.showToast({title: '保存失败，请重试', icon: 'none'});
      }
      // #endif

      // #ifdef APP-PLUS
      // App环境才使用uni.share API
      uni.share({
        provider: 'qq',
        scene: 'QZone', // 指定分享到QQ空间
        type: 0,
        title: `${this.userInfo.nickname || '我'}的相册`,
        summary: '扫码进入我的相册，看款选款直观，素材批量转存',
        imageUrl: this.qrCodeUrl || this.userInfo.userAvatar || '',
        success: () => {
          uni.showToast({title: '分享成功', icon: 'success'});
          this.hideSharePanel();
        },
        fail: (err) => {
          console.error('QQ空间分享失败:', err);
          // 如果分享失败，也尝试保存图片
          uni.showModal({
            title: '分享失败',
            content: '是否保存图片到相册，然后手动分享？',
            confirmText: '保存图片',
            cancelText: '取消',
            success: (res) => {
              if (res.confirm) {
                this.saveToPhone();
              }
            }
          });
        }
      });
      // #endif
    },
    addToWechatFavorite() {
      uni.showToast({
        title: '请长按二维码添加收藏',
        icon: 'none'
      });
    },
    async copyMiniProgramLink() {
      try {
        const res = await this.$post('/shop/generate-short-link', {});
        if (res && res.code === 200 && res.data) {
          uni.setClipboardData({
            data: res.data,
            success: () => {
              uni.showToast({
                title: '链接已复制',
                icon: 'success'
              });
              this.hideSharePanel();
            }
          });
        } else {
          uni.showToast({
            title: '生成链接失败',
            icon: 'none'
          });
        }
      } catch (e) {
        uni.showToast({
          title: '生成链接失败',
          icon: 'none'
        });
      }
    },
    copyAlbumLink() {
      const link = `https://mp.weixin.qq.com/s/${this.userInfo.userId || ''}`;
      uni.setClipboardData({
        data: link,
        success: () => {
          uni.showToast({
            title: '链接已复制',
            icon: 'success'
          });
          this.hideSharePanel();
        }
      });
    },
    /**
     * 生成海报图片，返回临时文件路径
     */
    async generatePosterImage(shareMode) {
      const _this = this;
      const query = uni.createSelectorQuery().in(this);

      const canvasNode = await new Promise((resolve, reject) => {
        query.select('#sharePosterCanvas')
            .fields({
              node: true,
              size: true
            })
            .exec((res) => {
              if (res && res[0] && res[0].node) resolve(res[0]);
              else reject(new Error('获取 Canvas 失败'));
            });
      });

      const canvas = canvasNode.node;
      const ctx = canvas.getContext('2d');
      const dpr = uni.getSystemInfoSync().pixelRatio || 2;

      const w = shareMode === 'qrcode' ? 400 : 750;
      const h = shareMode === 'qrcode' ? 400 : 1200;
      canvas.width = w * dpr;
      canvas.height = h * dpr;
      ctx.scale(dpr, dpr);

      const loadImage = (src) => {
        return new Promise((resolve, reject) => {
          const img = canvas.createImage();
          img.onload = () => resolve(img);
          img.onerror = () => reject(new Error('图片加载失败'));
          img.src = src;
        });
      };

      const downloadFile = (url) => {
        return new Promise((resolve) => {
          if (url && url.startsWith('http')) {
            uni.downloadFile({
              url: url,
              success: (res) => resolve(res.tempFilePath),
              fail: () => resolve('')
            });
          } else {
            resolve(url || '');
          }
        });
      };

      if (shareMode === 'qrcode') {
        uni.showLoading({
          title: '处理二维码...',
          mask: true
        });
        const qrPath = await downloadFile(this.qrCodeUrl);
        ctx.fillStyle = '#ffffff';
        this.roundRect(ctx, 0, 0, w, h, 24, true);
        if (qrPath) {
          try {
            const qrImg = await loadImage(qrPath);
            const qrSize = 360;
            const qrX = (w - qrSize) / 2;
            const qrY = (h - qrSize) / 2;
            ctx.drawImage(qrImg, qrX, qrY, qrSize, qrSize);
          } catch (e) {
          }
        }
        const tempFilePath = await new Promise((resolve, reject) => {
          uni.canvasToTempFilePath({
            canvas: canvas,
            fileType: 'jpg',
            quality: 1,
            success: (res) => resolve(res.tempFilePath),
            fail: reject
          }, this);
        });
        uni.hideLoading();
        return tempFilePath;
      } else {
        uni.showLoading({
          title: '正在生成海报...',
          mask: true
        });
        const [bgPath, avatarPath, qrPath, wxIconPath] = await Promise.all([
          downloadFile("https://qaw.wwyxc.xyz/api/files/images/public/55.jpg"),
          downloadFile(this.userInfo.userAvatar || "/static/logo.jpg"),
          downloadFile(this.qrCodeUrl),
          downloadFile("https://qaw.wwyxc.xyz/api/files/images/public/weixin.png")
        ]);

        if (bgPath) {
          try {
            const bgImg = await loadImage(bgPath);
            ctx.drawImage(bgImg, 0, 0, w, h);
          } catch (e) {
          }
        }

        const cardW = 560;
        const cardH = 920;
        const cardX = (w - cardW) / 2;
        const cardY = (h - cardH) / 2;
        const blueH = 280;
        const radius = 24;

        ctx.save();
        ctx.shadowColor = 'rgba(0,0,0,0.1)';
        ctx.shadowBlur = 30;
        ctx.shadowOffsetY = 15;
        ctx.fillStyle = '#ffffff';
        this.roundRect(ctx, cardX, cardY, cardW, cardH, radius, true);
        ctx.restore();

        const grd = ctx.createLinearGradient(cardX, cardY, cardX, cardY + blueH);
        grd.addColorStop(0, '#1A73E8');
        grd.addColorStop(1, '#87CEEB');
        ctx.fillStyle = grd;
        this.roundRect(ctx, cardX, cardY, cardW, blueH, {
          tl: radius,
          tr: radius,
          br: 0,
          bl: 0
        }, true);

        ctx.fillStyle = '#ffffff';
        ctx.beginPath();
        const arcDepth = 40;
        ctx.moveTo(cardX, cardY + blueH);
        ctx.quadraticCurveTo(cardX + cardW / 2, cardY + blueH - arcDepth, cardX + cardW, cardY + blueH);
        ctx.lineTo(cardX + cardW, cardY + blueH + 100);
        ctx.lineTo(cardX, cardY + blueH + 100);
        ctx.closePath();
        ctx.fill();

        const textCenterX = cardX + cardW / 2;
        ctx.fillStyle = '#ffffff';
        ctx.textAlign = 'center';
        ctx.font = 'bold 34px sans-serif';
        ctx.fillText('我的相册·小程序码', textCenterX, cardY + 75);
        ctx.font = '24px sans-serif';
        ctx.fillText('长按即可进入，实时查款搜图', textCenterX, cardY + 125);
        ctx.fillText('素材照片视频，批量下载发圈出货', textCenterX, cardY + 170);

        const avatarSize = 100;
        const avatarX = cardX + (cardW - avatarSize) / 2;
        const avatarY = cardY + blueH - (avatarSize / 2) - 15;

        if (avatarPath) {
          try {
            const avatarImg = await loadImage(avatarPath);
            ctx.save();
            ctx.beginPath();
            ctx.arc(avatarX + avatarSize / 2, avatarY + avatarSize / 2, avatarSize / 2, 0, Math.PI *
                2);
            ctx.clip();
            ctx.drawImage(avatarImg, avatarX, avatarY, avatarSize, avatarSize);
            ctx.restore();
            ctx.beginPath();
            ctx.arc(avatarX + avatarSize / 2, avatarY + avatarSize / 2, avatarSize / 2 + 4, 0, Math
                .PI * 2);
            ctx.strokeStyle = '#ffffff';
            ctx.lineWidth = 4;
            ctx.stroke();
          } catch (e) {
          }
        }

        ctx.fillStyle = '#333333';
        ctx.font = 'bold 30px sans-serif';
        ctx.fillText(this.userInfo.nickname || '用户', textCenterX, avatarY + avatarSize + 45);

        const qrcodeSize = 360;
        const qrcodeX = cardX + (cardW - qrcodeSize) / 2;
        const qrcodeY = avatarY + avatarSize + 85;

        if (qrPath) {
          try {
            const qrImg = await loadImage(qrPath);
            ctx.drawImage(qrImg, qrcodeX, qrcodeY, qrcodeSize, qrcodeSize);
          } catch (e) {
          }
        }

        if (wxIconPath) {
          try {
            const wxIcon = await loadImage(wxIconPath);
            const iconSize = 44;
            const tipText = "长按识别小程序码";
            ctx.font = '28px sans-serif';
            const textWidth = ctx.measureText(tipText).width;
            const totalW = iconSize + 15 + textWidth;
            const startX = textCenterX - totalW / 2;
            const tipY = cardY + cardH - 65;
            ctx.drawImage(wxIcon, startX, tipY, iconSize, iconSize);
            ctx.fillStyle = '#333333';
            ctx.textAlign = 'left';
            ctx.fillText(tipText, startX + iconSize + 15, tipY + iconSize - 10);
          } catch (e) {
          }
        }

        const tempFilePath = await new Promise((resolve, reject) => {
          uni.canvasToTempFilePath({
            canvas: canvas,
            fileType: 'jpg',
            quality: 1,
            success: (res) => resolve(res.tempFilePath),
            fail: reject
          }, this);
        });

        uni.hideLoading();
        return tempFilePath;
      }
    },
    /**
     * 分享海报图片给微信好友（直接发送图片，非小程序卡片）
     * @author xyq
     */
    async shareImageToFriend() {
      try {
        uni.showLoading({title: '生成海报中...', mask: true});
        const tempFilePath = await this.generatePosterImage(this.shareMode);
        uni.hideLoading();

        // #ifdef MP-WEIXIN
        wx.showShareImageMenu({
          path: tempFilePath,
          success: () => {
            this.hideSharePanel();
          },
          fail: (err) => {
            console.error('分享图片失败:', err);
            uni.showToast({title: '分享失败，请重试', icon: 'none'});
          }
        });
        // #endif
      } catch (e) {
        uni.hideLoading();
        console.error('生成海报失败:', e);
        uni.showToast({title: '生成海报失败: ' + (e.errMsg || e.message || '未知错误'), icon: 'none'});
      }
    },
    /**
     * 保存海报到手机相册
     * @author xyq
     */
    async saveToPhone() {
      try {
        const setting = await new Promise((resolve) => {
          uni.getSetting({
            success: resolve,
            fail: () => resolve(null)
          });
        });
        const auth = setting && setting.authSetting && setting.authSetting['scope.writePhotosAlbum'];
        if (auth === false) {
          uni.showModal({
            title: '需要相册权限',
            content: '请允许保存图片到相册',
            confirmText: '去设置',
            success: (res) => {
              if (res.confirm) {
                uni.openSetting();
              }
            }
          });
          return;
        }

        uni.showLoading({
          title: '保存中...',
          mask: true
        });
        const tempFilePath = await this.generatePosterImage(this.shareMode);

        await new Promise((resolve, reject) => {
          uni.saveImageToPhotosAlbum({
            filePath: tempFilePath,
            success: resolve,
            fail: reject
          });
        });

        uni.hideLoading();
        uni.showToast({
          title: '保存成功',
          icon: 'success'
        });
        this.hideSharePanel();
      } catch (e) {
        console.error('保存流程异常:', e);
        uni.hideLoading();
        uni.showToast({
          title: '保存失败: ' + (e.errMsg || e.message || '未知错误'),
          icon: 'none'
        });
      }
    },
  }
}
</script>

<style scoped lang="scss">
.container {
  min-height: 100vh;
  background-color: #ffffff;
  padding: 40rpx 40rpx 160rpx;
  box-sizing: border-box;
  overflow-x: hidden;
}

/* 标签切换 */
.tab-header {
  display: flex;
  justify-content: flex-start;
  gap: 24rpx;
  margin-bottom: 40rpx;
  flex-wrap: nowrap;
  align-items: center;
}

.tab-item {
  display: flex;
  align-items: center;
  gap: 12rpx;
  padding: 20rpx 40rpx;
  border-radius: 32rpx;
  background-color: #F5F5F5;
  transition: all 0.3s ease;
  flex-shrink: 0;
  min-width: fit-content;

  &.active {
    background: #3576f5;
    color: #fff;
    box-shadow: 0 8rpx 24rpx rgba(53, 118, 245, 0.3);
  }

  text {
    font-size: 28rpx;
    font-weight: 500;
    white-space: nowrap;
  }
}

.tab-icon {
  width: 32rpx;
  height: 32rpx;
  filter: brightness(0);
  transition: filter 0.3s ease;
  flex-shrink: 0;

  &.tab-icon-active {
    filter: brightness(0) invert(1);
  }
}

/* 用户信息区域 */
.user-info-section {
  display: flex;
  align-items: flex-start;
  gap: 20rpx;
  margin-bottom: 16rpx;
  padding-left: 0;
}

/* 第二个用户信息区域 */
.user-info-section.second-section {
  margin-top: 40rpx;
}

.user-avatar {
  width: 80rpx;
  height: 80rpx;
  border-radius: 50%;
  border: 4rpx solid #fff;
  box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.1);
  flex-shrink: 0;
}

.user-avatar-placeholder {
  background: rgba(0, 102, 204, 0.08);
}

.user-name {
  font-size: 32rpx;
  font-weight: 600;
  color: #0066CC;
  line-height: 1.5;
  padding-top: 4rpx;
}

/* 引导文案 */
.guide-text {
  display: flex;
  flex-direction: column;
  gap: 16rpx;
  margin-bottom: 32rpx;
  align-items: flex-start;
  padding-left: 100rpx;
  /* 头像宽度(80rpx) + 间距(20rpx) */
  margin-top: -40rpx;

  text {
    font-size: 28rpx;
    color: #999999;
    line-height: 1.6;
  }
}

/* 海报样式 */
.poster-wrap {
  border-radius: 32rpx;
  margin: 20rpx 0;
  position: relative;
  overflow: visible !important;
  height: 560rpx;
  width: 100%;
  z-index: 0;
}

.poster-bg {
  width: 130%;
  height: 140%;
  z-index: 0;
  border-radius: 32rpx;
  object-fit: cover;
  position: absolute;
  top: 0;
  left: 50%;
  transform: translateX(-50%);
}

.poster-card {
  width: 60%;
  max-width: 420rpx;
  border-radius: 24rpx;
  overflow: visible;
  box-shadow: 0 12rpx 40rpx rgba(0, 0, 0, 0.15);
  position: absolute;
  top: 70%;
  left: 50%;
  transform: translate(-50%, -50%);
  z-index: 1;
}

.poster-top {
  background: linear-gradient(180deg, #1A73E8 0%, #87CEEB 100%);
  padding: 32rpx 24rpx 50rpx;
  position: relative;
  border-radius: 24rpx 24rpx 0 0;
  overflow: visible;
}

.poster-top::after {
  content: '';
  position: absolute;
  bottom: -20rpx;
  left: 50%;
  transform: translateX(-50%);
  width: 100%;
  height: 40rpx;
  background: #ffffff;
  border-radius: 50% 50% 0 0;
  z-index: 1;
}

.poster-header {
  display: flex;
  flex-direction: column;
  align-items: center;
  position: relative;
  z-index: 2;
}

.poster-title {
  font-size: 32rpx;
  font-weight: 700;
  color: #ffffff;
  text-align: center;
  margin-bottom: 12rpx;
}

.poster-desc {
  font-size: 22rpx;
  color: rgba(255, 255, 255, 0.95);
  text-align: center;
  line-height: 1.6;
}

.avatar-wrapper {
  position: absolute;
  bottom: 0;
  left: 50%;
  transform: translateX(-50%) translateY(50%);
  z-index: 10;
}

.poster-avatar {
  width: 80rpx;
  height: 80rpx;
  border-radius: 50%;
  border: 3rpx solid #ffffff;
  box-shadow: 0 4rpx 16rpx rgba(0, 0, 0, 0.15);
}

.poster-avatar-placeholder {
  background: rgba(255, 255, 255, 0.7);
}

.poster-bottom {
  background: #ffffff;
  padding: 60rpx 24rpx 32rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  border-radius: 0 0 24rpx 24rpx;
  position: relative;
  margin-top: 0;
}

.poster-nickname {
  font-size: 28rpx;
  font-weight: 500;
  color: #000000;
  margin-bottom: 24rpx;
}

.poster-qrcode-wrap {
  width: 200rpx;
  height: 200rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 48rpx;
}

.poster-qrcode {
  width: 100%;
  height: 100%;
}

.poster-qrcode-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f5f5;
  border-radius: 12rpx;
}

.poster-qrcode-placeholder text {
  font-size: 24rpx;
  color: #999;
}

.poster-tip {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12rpx;
}

.poster-tip-icon {
  width: 40rpx;
  height: 40rpx;
  color: #045c10;
}

.poster-tip text {
  font-size: 28rpx;
  color: #333333;
}

.bottom-action {
  padding: 24rpx 0;
}

.bottom-action.first-action {
  margin-top: 35%;
}

.share-btn {
  width: 70%;
  max-width: 500rpx;
  min-width: 280rpx;
  height: 80rpx;
  background: #3576f5;
  border-radius: 40rpx;
  font-size: 30rpx;
  font-weight: 600;
  color: #ffffff;
  border: none;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-left: 100rpx;
}

.share-btn::after {
  border: none;
}

.qrcode-display {
  display: flex;
  justify-content: flex-start;
  padding: 40rpx 0;
  padding-left: 100rpx;
}

.qrcode-image {
  width: 70%;
  max-width: 400rpx;
  min-width: 280rpx;
  aspect-ratio: 1;
}

.qrcode-placeholder {
  width: 70%;
  max-width: 400rpx;
  min-width: 280rpx;
  aspect-ratio: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f5f5;
}

.qrcode-placeholder text {
  font-size: 28rpx;
  color: #999;
}

/* 分享面板样式 */
.share-panel-mask {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  background: rgba(0, 0, 0, 0.6);
  z-index: 999;
  display: flex;
  flex-direction: column;
  justify-content: flex-end;
}

.share-panel {
  background: #f5f5f5;
  border-radius: 32rpx 32rpx 0 0;
  max-height: 93vh;
  overflow-y: auto;
  overflow-x: visible;
}

.share-panel-header {
  padding: 120rpx 100rpx 60rpx;
  display: flex;
  justify-content: center;
  align-items: flex-start;
  overflow: visible;
}

.share-qrcode-card {
  width: 400rpx;
  background: #fff;
  border-radius: 24rpx;
  padding: 40rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  box-shadow: 0 8rpx 32rpx rgba(0, 0, 0, 0.1);
}

.share-card-qrcode-wrap {
  display: flex;
  flex-direction: column;
  align-items: center;
}

.share-card-qrcode {
  width: 320rpx;
  height: 320rpx;
}

.share-card-qrcode-placeholder {
  width: 320rpx;
  height: 320rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #f5f5f5;
  border-radius: 16rpx;
}

.share-card-qrcode-placeholder text {
  font-size: 26rpx;
  color: #999;
}

.share-poster-preview {
  position: relative;
  overflow: visible !important;
  height: 560rpx;
  width: 100%;
  z-index: 0;
  margin: 40rpx auto;
  max-width: 90%;
}

.share-poster-bg {
  width: 98%;
  height: 130%;
  z-index: 0;
  object-fit: cover;
  position: absolute;
  top: -20%;
  left: 50%;
  transform: translateX(-50%);
}

.share-poster-card {
  width: 75%;
  max-width: 480rpx;
  border-radius: 24rpx;
  overflow: visible;
  box-shadow: 0 12rpx 40rpx rgba(0, 0, 0, 0.15);
  position: absolute;
  top: 45%;
  left: 50%;
  transform: translate(-50%, -50%);
  z-index: 1;
}

.poster-card-avatar {
  width: 100rpx;
  height: 100rpx;
  border-radius: 50%;
  border: 4rpx solid #fff;
  box-shadow: 0 4rpx 16rpx rgba(0, 0, 0, 0.15);
}

.share-options {
  background: #fff;
  padding: 32rpx;
  margin-top: 16rpx;
}

.share-options-title {
  font-size: 28rpx;
  color: #999;
  margin-bottom: 24rpx;
  text-align: center;
}

.share-options-grid {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-start;
}

// 修改点：确保 button 按钮在分享面板中样式重置
.share-option-item {
  width: 33.33%;
  display: flex;
  flex-direction: column;
  align-items: center;
  margin-bottom: 32rpx;
  background: transparent; // 去背景
  padding: 0;
  border: none; // 去边框
  line-height: inherit;

  &::after {
    border: none;
  }
}

.share-option-icon {
  width: 100rpx;
  height: 100rpx;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 12rpx;
}

.share-option-icon.wechat {
  background: #07C160;
}

.share-option-icon.moments {
  background: #2AAE67;
}

.share-option-icon.favorite {
  background: #F76260;
}

.share-option-icon.link {
  background: #3576f5;
}

.share-option-icon.album-link {
  background: #9C27B0;
}

.share-option-icon.save {
  background: #FF9800;
}

.share-option-text {
  font-size: 24rpx;
  color: #333;
}

.share-panel-cancel {
  background: #fff;
  padding: 32rpx;
  text-align: center;
  border-top: 1rpx solid #eee;
}

.share-panel-cancel text {
  font-size: 32rpx;
  color: #333;
}
</style>
