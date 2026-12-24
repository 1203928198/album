<template>
  <view class="container">
    <!-- 主要内容区域 -->
    <scroll-view scroll-y class="main-content">
      <!-- 个人收款码卡片 -->
      <view class="card personal-card">
        <view class="card-header">
          <text class="header-title">{{ billAmount ? '扫码支付本单' : '扫码向我付款' }}</text>
          <!-- <u-icon name="more-dot-fill" size="36" color="#999"></u-icon> -->
        </view>

        <view class="card-body">
          <!-- 开单收款：展示本单金额与订单号 -->
          <view v-if="billAmount || billOrderNo" class="bill-pay-banner">
            <text v-if="billAmount" class="bill-pay-amount">¥{{ billAmount }}</text>
            <text v-if="billOrderNo" class="bill-pay-order" @click="copyBillOrderNo">订单号 {{ billOrderNo }}</text>
            <text class="bill-pay-tip">请客户扫码完成支付</text>
          </view>
          <!-- 二维码区域 -->
          <view class="qrcode-container">
            <view class="qrcode-wrapper">
              <image
                v-if="qrCodeUrl && !qrCodeLoading && !qrCodeError"
                :src="qrCodeUrl"
                class="qrcode-image"
                mode="aspectFit"
                @load="handleQrCodeLoad"
                @error="handleQrCodeError"
              ></image>
              <view v-else class="qrcode-placeholder" @click="qrCodeError ? generateQrCode(true) : null">
                <text>{{ qrCodeError ? '二维码加载失败，点击重试' : '二维码生成中...' }}</text>
              </view>
              
              <!-- 用户头像覆盖层 -->
              <view v-show="qrCodeUrl && !qrCodeLoading && !qrCodeError" class="avatar-overlay">
                <image 
                  :src="userInfo.avatarUrl" 
                  class="user-avatar"
                  mode="aspectFill"
                ></image>
              </view>
            </view>
            
            <!-- 操作按钮 -->
            <view class="action-buttons">
              <view class="action-btn" @click="refreshQrCode">
                <text class="btn-text">刷新</text>
              </view>
              <view class="divider"></view>
              <view class="action-btn" @click="saveQrCode">
                <text class="btn-text">保存</text>
              </view>
            </view>
          </view>

          <!-- 支付方式 -->
          <view class="payment-methods">
            <view class="method-item">
              <u-icon name="weixin-fill" size="80" color="#07C160"></u-icon>
              <text class="method-name">微信支付</text>
            </view>
            <view class="method-item">
              <uni-icons type="wallet-filled" size="45" color="#FFA500"></uni-icons>
              <text class="method-name">信用卡</text>
            </view>
          </view>
        </view>
      </view>

      <!-- 底部菜单 -->
      <view class="menu-card">
        <view class="menu-item" @click="navigatorTo('/subpages/mine/mywallet/mywallet')">
          <u-icon name="red-packet-fill" size="40" color="#fff"></u-icon>
          <text class="menu-text">我的钱包</text>
          <u-icon name="arrow-right" size="32" color="rgba(255,255,255,0.6)"></u-icon>
        </view>
        
        <view class="menu-item" @click="openSettings">
          <u-icon name="setting-fill" size="40" color="#fff"></u-icon>
          <text class="menu-text">收款设置</text>
          <u-icon name="arrow-right" size="32" color="rgba(255,255,255,0.6)"></u-icon>
        </view>
      </view>
    </scroll-view>
    
    <!-- 收款设置弹窗 -->
    <u-popup v-model="settingsPopupVisible" mode="bottom" :round="16" :safe-area-inset-bottom="true">
      <view class="settings-popup">
        <view class="popup-header">
          <text class="popup-title">收款码设置</text>
          <u-icon name="close" size="40" color="#999" @click="closeSettings"></u-icon>
        </view>
        
        <view class="settings-content">
          <view class="divider-line"></view>
          
          <!-- 获取客户微信昵称 -->
          <view class="setting-item with-desc">
            <view class="setting-main">
              <text class="setting-label">获取客户微信昵称</text>
              <u-icon name="info-circle" size="32" color="#ccc"></u-icon>
            </view>
            <text class="setting-desc">识别付款客户身份、便于发货、售后处理</text>
            <u-switch v-model="enableWechatNickname" active-color="#07C160" size="48"></u-switch>
          </view>
        </view>
        
        <view class="popup-footer">
          <button class="save-btn" @click="saveSettings">保存</button>
        </view>
      </view>
    </u-popup>
    
    <!-- 隐藏的Canvas用于生成二维码 -->
    <canvas 
      canvas-id="qrcodeCanvas" 
      class="hidden-canvas"
      :style="{ width: canvasSize + 'px', height: canvasSize + 'px' }"
    ></canvas>
    
    <!-- 隐藏的Canvas用于绘制完整收款码 -->
    <canvas 
      canvas-id="paymentCodeCanvas" 
      class="hidden-canvas"
      style="width: 750px; height: 1200px;"
    ></canvas>
  </view>
</template>

<script>
import baseURL, {
	uploadUrl,
} from '@/utils/BaseUrl';
import drawQrcode from 'weapp-qrcode';
import { get } from '@/utils/http.js';

export default {
  data() {
    return {
      userInfo: {},
      qrCodeUrl: '',
      qrCodeLoading: false,
      qrCodeError: false,
      qrCodeRetryCount: 0,
      canvasSize: 600, // Canvas生成尺寸（导出时降采样到400，防止定位块被裁切）
      settingsPopupVisible: false, // 设置弹窗显示状态
      enableWechatNickname: false, // 获取客户微信昵称开关
      wechatAppId: '', // 微信公众号AppID
      paymentDomain: '', // 支付回调域名
      billOrderNo: '', // 商家开单带入的订单号
      billAmount: '' // 商家开单带入的应收金额
    };
  },
  async onLoad(options) {
    if (options) {
      this.billOrderNo = options.orderNo ? String(options.orderNo) : '';
      const amt = options.amount != null ? String(options.amount) : '';
      this.billAmount = amt ? amt.replace(/[^\d.]/g, '') : '';
      if (this.billOrderNo || this.billAmount) {
        uni.setNavigationBarTitle({ title: '本单收款' });
      }
    }
    await this.loadSystemConfig(); // 先加载系统配置
    this.loadUserInfo();
    this.loadSettings();
    this.generateQrCode();
  },
  onShow() {
    this.loadUserInfo();
  },
  methods: {
    goBack() {
      uni.navigateBack();
    },

    copyBillOrderNo() {
      if (!this.billOrderNo) return;
      uni.setClipboardData({
        data: this.billOrderNo,
        success: () => uni.showToast({ title: '订单号已复制', icon: 'none' })
      });
    },
    
    /**
     * 加载系统配置（微信公众号AppID和支付域名）
     */
    async loadSystemConfig() {
      try {
        console.log('[payment-qrcode] loading system config...');
        // 使用商家可读接口，勿调 /admin/**（普通用户会 403「拒绝访问」）
        const res = await get('/system-config/payment-code', {}, {
          showLoading: false,
          showError: false
        });
        
        if (res.code === 200 && res.data) {
          this.wechatAppId = res.data.appId || 'wx12486a773c64f878';
          this.paymentDomain = res.data.domain || 'http://4.wwyxc.xyz';
          console.log('[payment-qrcode] wechat appid loaded:', this.wechatAppId);
          console.log('[payment-qrcode] payment domain loaded:', this.paymentDomain);
        } else {
          console.warn('[payment-qrcode] system config load failed, using defaults');
          this.wechatAppId = 'wx12486a773c64f878';
          this.paymentDomain = 'http://4.wwyxc.xyz';
        }
      } catch (err) {
        console.error('[payment-qrcode] load system config error:', err);
        this.wechatAppId = 'wx12486a773c64f878';
        this.paymentDomain = 'http://4.wwyxc.xyz';
      }
    },
    
    loadUserInfo() {
      try {
        const stored = uni.getStorageSync('userInfo');
        if (stored) {
		  let avatarUrl = 'https://foruda.gitee.com/avatar/1712499563041832938/964290_cjlgb_1712499563.png';
		  // 如果有头像文件名，获取头像URL
		  if (stored.avatarName) {
		  	avatarUrl = `${uploadUrl}${stored.avatarName.replace(/\/uploads\//g, '')}`
		  }
		  this.userInfo = { ...stored, avatarUrl }
        }
      } catch (err) {
        console.error('[payment-qrcode] load user info error:', err);
      }

      console.log('[payment-qrcode] user info:', this.userInfo);
    },
    
    async generateQrCode(retry = false) {
      if (!retry) {
        this.qrCodeRetryCount = 0;
      }
      
      // 先清除现有二维码，显示"生成中"状态
      this.qrCodeUrl = '';
      this.qrCodeLoading = true;
      this.qrCodeError = false;
      
      try {
        const shopId = this.userInfo.userId;
        
        // 确保配置已加载，如果未加载则使用默认值
        const appId = this.wechatAppId || 'wx12486a773c64f878';
        const domain = this.paymentDomain || 'http://4.wwyxc.xyz';
        
        // URL编码域名
        const encodedDomain = encodeURIComponent(`${domain}/pages/payment/payment`);

		// 应用授权作用域，snsapi_base （不弹出授权页面，直接跳转，只能获取用户openid），snsapi_userinfo （弹出授权页面，可通过openid拿到昵称、性别、所在地。并且， 即使在未关注的情况下，只要用户授权，也能获取其信息 ）
		const scope = this.enableWechatNickname ? 'snsapi_userinfo' : 'snsapi_base'
        
        // state 携带店铺；开单场景额外带订单号与金额，便于支付页识别
        let state = `shopId=${shopId}`;
        if (this.billOrderNo) state += `&orderNo=${this.billOrderNo}`;
        if (this.billAmount) state += `&amount=${this.billAmount}`;
        const qrcodeUrl = `https://open.weixin.qq.com/connect/oauth2/authorize?appid=${appId}&redirect_uri=${encodedDomain}&response_type=code&scope=${scope}&state=${encodeURIComponent(state)}#wechat_redirect`;
        console.log('[payment-qrcode] generated qrcode url :', qrcodeUrl);
        
        // 使用 weapp-qrcode 库生成二维码
        await this.drawQRCodeWithCanvas(qrcodeUrl);
        
        this.qrCodeLoading = false;
      } catch (err) {
        console.error('[payment-qrcode] generate error:', err);
        this.qrCodeLoading = false;
        this.qrCodeError = true;
      }
    },
    
    /**
     * 使用Canvas绘制二维码并转换为图片
     */
    drawQRCodeWithCanvas(text) {
      return new Promise((resolve, reject) => {
        // 使用weapp-qrcode绘制二维码到Canvas
        drawQrcode({
          width: this.canvasSize,
          height: this.canvasSize,
          canvasId: 'qrcodeCanvas',
          text: text,
          _this: this, // 传入当前组件实例
          callback: (res) => {
            if (res) {
              // 延迟导出，等微信Canvas渲染引擎将像素真正写入画布
              setTimeout(() => {
                uni.canvasToTempFilePath({
                  canvasId: 'qrcodeCanvas',
                  x: 0,
                  y: 0,
                  width: this.canvasSize,
                  height: this.canvasSize,
                  destWidth: 400,
                  destHeight: 400,
                  fileType: 'png',
                  quality: 1,
                  success: (canvasRes) => {
                    this.qrCodeUrl = canvasRes.tempFilePath;
                    resolve();
                  },
                  fail: (err) => {
                    console.error('[payment-qrcode] canvasToTempFilePath error:', err);
                    reject(err);
                  }
                }, this);
              }, 300);
            } else {
              reject(new Error('QR code generation failed'));
            }
          }
        });
      });
    },
    
    handleQrCodeLoad() {
      this.qrCodeLoading = false;
      this.qrCodeError = false;
      this.qrCodeRetryCount = 0;
    },
    
    handleQrCodeError() {
      this.qrCodeLoading = false;
      this.qrCodeError = true;
      
      if (this.qrCodeRetryCount >= 2) return;
      
      this.qrCodeRetryCount += 1;
      setTimeout(() => {
        this.generateQrCode(true);
      }, 500);
    },
    
    /**
     * 刷新二维码（异步调用，与保存设置保持一致）
     */
    refreshQrCode() {
      this.qrCodeLoading = true;
      this.$nextTick(() => {
        setTimeout(() => {
          this.generateQrCode();
        }, 100);
      });
    },
    
    async saveQrCode() {
      if (!this.qrCodeUrl) {
        uni.showToast({
          title: '二维码未生成',
          icon: 'none'
        });
        return;
      }
      
      try {
        // 显示加载提示
        uni.showLoading({
          title: '生成收款码中...'
        });
        
        // 使用Canvas绘制完整的收款码图片
        const paymentCodePath = await this.drawPaymentCode();
        
        // #ifdef H5
        // H5环境：使用浏览器原生下载功能
        this.saveImageInH5(paymentCodePath);
        // #endif
        
        // #ifndef H5
        // 小程序/App环境：使用uni-app API保存到相册
        uni.saveImageToPhotosAlbum({
          filePath: paymentCodePath,
          success: () => {
            uni.hideLoading();
            uni.showToast({
              title: '保存成功',
              icon: 'success'
            });
          },
          fail: (err) => {
            console.error('[payment-qrcode] save image error:', err);
            uni.hideLoading();
            
            // 检查是否是权限问题
            const errMsg = err.errMsg || '';
            if (errMsg.includes('auth deny') || errMsg.includes('authorize')) {
              uni.showModal({
                title: '提示',
                content: '需要相册访问权限才能保存图片，请在设置中开启',
                showCancel: true,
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
        // #endif
      } catch (err) {
        console.error('[payment-qrcode] generate payment code error:', err);
        uni.hideLoading();
        uni.showToast({
          title: '生成失败',
          icon: 'none'
        });
      }
    },
    
    /**
     * H5环境下保存图片（使用浏览器原生下载）
     */
    saveImageInH5(filePath) {
      try {
        // 创建一个隐藏的a标签用于下载
        const link = document.createElement('a');
        link.href = filePath;
        link.download = `收款码_${new Date().getTime()}.png`;
        link.style.display = 'none';
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
        
        uni.hideLoading();
        uni.showToast({
          title: '已开始下载',
          icon: 'success'
        });
      } catch (err) {
        console.error('[payment-qrcode] H5 save image error:', err);
        uni.hideLoading();
        uni.showToast({
          title: '下载失败',
          icon: 'none'
        });
      }
    },

    /**
     * 绘制完整的收款码图片（包含绿色背景、标题、二维码、头像等）
     */
    drawPaymentCode() {
      return new Promise(async (resolve, reject) => {
        const ctx = uni.createCanvasContext('paymentCodeCanvas', this);
        
        // 画布尺寸
        const canvasWidth = 750;
        const canvasHeight = 1200;
        
        // 1. 绘制绿色背景
        ctx.setFillStyle('#07C160');
        ctx.fillRect(0, 0, canvasWidth, canvasHeight);
        
        // 2. 绘制顶部标题 "扫码向我付款"
        ctx.setFillStyle('#FFFFFF');
        ctx.setFontSize(64);
        ctx.setTextAlign('center');
        ctx.fillText('扫码向我付款', canvasWidth / 2, 120);
        
        // 3. 绘制白色圆角矩形二维码区域
        const qrBoxX = 75;
        const qrBoxY = 200;
        const qrBoxSize = 600;
        const borderRadius = 40;
        
        ctx.beginPath();
        ctx.moveTo(qrBoxX + borderRadius, qrBoxY);
        ctx.lineTo(qrBoxX + qrBoxSize - borderRadius, qrBoxY);
        ctx.arcTo(qrBoxX + qrBoxSize, qrBoxY, qrBoxX + qrBoxSize, qrBoxY + borderRadius, borderRadius);
        ctx.lineTo(qrBoxX + qrBoxSize, qrBoxY + qrBoxSize - borderRadius);
        ctx.arcTo(qrBoxX + qrBoxSize, qrBoxY + qrBoxSize, qrBoxX + qrBoxSize - borderRadius, qrBoxY + qrBoxSize, borderRadius);
        ctx.lineTo(qrBoxX + borderRadius, qrBoxY + qrBoxSize);
        ctx.arcTo(qrBoxX, qrBoxY + qrBoxSize, qrBoxX, qrBoxY + qrBoxSize - borderRadius, borderRadius);
        ctx.lineTo(qrBoxX, qrBoxY + borderRadius);
        ctx.arcTo(qrBoxX, qrBoxY, qrBoxX + borderRadius, qrBoxY, borderRadius);
        ctx.closePath();
        ctx.setFillStyle('#FFFFFF');
        ctx.fill();
        
        // 4. 绘制二维码（带容错处理）
        let qrImagePath = this.qrCodeUrl;
        
        // 如果二维码未生成，则重新生成
        // if (!qrImagePath || qrImagePath === '') {
        if (true) {
          console.log('[payment-qrcode] qrcode not found, regenerating...');
          
          try {
            // 构建二维码URL
            const shopId = this.userInfo.userId;
            const appId = this.wechatAppId || 'wx12486a773c64f878';
            const domain = this.paymentDomain || 'http://4.wwyxc.xyz';
            const encodedDomain = encodeURIComponent(`${domain}/pages/payment/payment`);
            const qrcodeText = `https://open.weixin.qq.com/connect/oauth2/authorize?appid=${appId}&redirect_uri=${encodedDomain}&response_type=code&scope=snsapi_userinfo&state=shopId%3D${shopId}#wechat_redirect`;
            
            // 使用 weapp-qrcode 生成二维码
            await new Promise((resolveQr, rejectQr) => {
              drawQrcode({
                width: this.canvasSize,
                height: this.canvasSize,
                canvasId: 'qrcodeCanvas',
                text: qrcodeText,
                _this: this,
                callback: (res) => {
                  if (res) {
                    resolveQr();
                  } else {
                    rejectQr(new Error('QR code generation failed'));
                  }
                }
              });
            });
            
            // 等微信Canvas渲染引擎完成像素写入
            await new Promise(r => setTimeout(r, 300));
            
            // 将生成的二维码转换为临时文件
            const qrTempFile = await new Promise((resolveFile, rejectFile) => {
              uni.canvasToTempFilePath({
                canvasId: 'qrcodeCanvas',
                x: 0,
                y: 0,
                width: this.canvasSize,
                height: this.canvasSize,
                destWidth: this.canvasSize,
                destHeight: this.canvasSize,
                fileType: 'png',
                quality: 1,
                success: resolveFile,
                fail: rejectFile
              }, this);
            });
            
            // 更新 qrCodeUrl
            qrImagePath = qrTempFile.tempFilePath;
            this.qrCodeUrl = qrImagePath;
            console.log('[payment-qrcode] qrcode regenerated successfully');
          } catch (err) {
            console.error('[payment-qrcode] qrcode regeneration failed:', err);
            throw err; // 抛出错误，中断保存流程
          }
        } else {
          console.log('[payment-qrcode] using existing qrcode');
        }
        
        // 将二维码绘制到白色圆角矩形内
        ctx.drawImage(qrImagePath, qrBoxX + 50, qrBoxY + 50, 500, 500);
        
        // 5. 绘制用户头像（圆角矩形）
        const avatarSize = 120;
        const avatarX = canvasWidth / 2 - avatarSize / 2;
        const avatarY = qrBoxY + qrBoxSize / 2 - avatarSize / 2;
        const avatarBorderRadius = 20;
        
        // 绘制白色圆角矩形背景
        const bgSize = avatarSize + 16;
        const bgX = canvasWidth / 2 - bgSize / 2;
        const bgY = qrBoxY + qrBoxSize / 2 - bgSize / 2;
        
        ctx.beginPath();
        ctx.moveTo(bgX + avatarBorderRadius, bgY);
        ctx.lineTo(bgX + bgSize - avatarBorderRadius, bgY);
        ctx.arcTo(bgX + bgSize, bgY, bgX + bgSize, bgY + avatarBorderRadius, avatarBorderRadius);
        ctx.lineTo(bgX + bgSize, bgY + bgSize - avatarBorderRadius);
        ctx.arcTo(bgX + bgSize, bgY + bgSize, bgX + bgSize - avatarBorderRadius, bgY + bgSize, avatarBorderRadius);
        ctx.lineTo(bgX + avatarBorderRadius, bgY + bgSize);
        ctx.arcTo(bgX, bgY + bgSize, bgX, bgY + bgSize - avatarBorderRadius, avatarBorderRadius);
        ctx.lineTo(bgX, bgY + avatarBorderRadius);
        ctx.arcTo(bgX, bgY, bgX + avatarBorderRadius, bgY, avatarBorderRadius);
        ctx.closePath();
        ctx.setFillStyle('#FFFFFF');
        ctx.fill();
        
        // 如果有用户头像，先下载到本地再绘制
        if (this.userInfo.avatarUrl) {
          console.log('[payment-qrcode] download user avatar:', this.userInfo.avatarUrl);
          
          try {
            // 使用 Promise 包装 uni.downloadFile
            const downloadRes = await new Promise((resolveDownload, rejectDownload) => {
              uni.downloadFile({
                url: this.userInfo.avatarUrl,
                success: resolveDownload,
                fail: rejectDownload
              });
            });
            
            if (downloadRes.statusCode === 200) {
              console.log('[payment-qrcode] avatar downloaded successfully:', downloadRes.tempFilePath);
              
              // 使用下载的本地临时文件路径绘制头像
              ctx.save();
              ctx.beginPath();
              ctx.moveTo(avatarX + avatarBorderRadius, avatarY);
              ctx.lineTo(avatarX + avatarSize - avatarBorderRadius, avatarY);
              ctx.arcTo(avatarX + avatarSize, avatarY, avatarX + avatarSize, avatarY + avatarBorderRadius, avatarBorderRadius);
              ctx.lineTo(avatarX + avatarSize, avatarY + avatarSize - avatarBorderRadius);
              ctx.arcTo(avatarX + avatarSize, avatarY + avatarSize, avatarX + avatarSize - avatarBorderRadius, avatarY + avatarSize, avatarBorderRadius);
              ctx.lineTo(avatarX + avatarBorderRadius, avatarY + avatarSize);
              ctx.arcTo(avatarX, avatarY + avatarSize, avatarX, avatarY + avatarSize - avatarBorderRadius, avatarBorderRadius);
              ctx.lineTo(avatarX, avatarY + avatarBorderRadius);
              ctx.arcTo(avatarX, avatarY, avatarX + avatarBorderRadius, avatarY, avatarBorderRadius);
              ctx.closePath();
              ctx.clip();
              ctx.drawImage(downloadRes.tempFilePath, avatarX, avatarY, avatarSize, avatarSize);
              ctx.restore();
            } else {
              console.error('[payment-qrcode] avatar download failed, status:', downloadRes.statusCode);
            }
          } catch (err) {
            console.error('[payment-qrcode] avatar download error:', err);
          }
        }
        
        // 继续绘制后续内容
        this.drawPaymentCodeContent(ctx, canvasWidth, canvasHeight, qrBoxY, qrBoxSize, resolve, reject);
      });
    },
    
    drawPaymentCodeContent(ctx, canvasWidth, canvasHeight, qrBoxY, qrBoxSize, resolve, reject) {
      // 6. 绘制用户名
      ctx.setFillStyle('#FFFFFF');
      ctx.setFontSize(48);
      ctx.setTextAlign('center');
      ctx.fillText(this.userInfo.nickname || '你们', canvasWidth / 2, qrBoxY + qrBoxSize + 100);
      
      // 7. 绘制底部白色区域
      const bottomY = qrBoxY + qrBoxSize + 200;
      ctx.setFillStyle('#FFFFFF');
      ctx.fillRect(0, bottomY, canvasWidth, canvasHeight - bottomY);
      
      // 8. 绘制微信支付图标和文字
      // 微信支付图标（简化版：绿色圆形+对勾）
      const wechatX = 150;
      const wechatY = bottomY + 100;
      ctx.beginPath();
      ctx.arc(wechatX, wechatY, 40, 0, 2 * Math.PI);
      ctx.setFillStyle('#07C160');
      ctx.fill();
      
      // 对勾
      ctx.setStrokeStyle('#FFFFFF');
      ctx.setLineWidth(6);
      ctx.beginPath();
      ctx.moveTo(wechatX - 15, wechatY);
      ctx.lineTo(wechatX - 5, wechatY + 10);
      ctx.lineTo(wechatX + 15, wechatY - 10);
      ctx.stroke();
      
      // 微信支付文字
      ctx.setFillStyle('#333333');
      ctx.setFontSize(40);
      ctx.setTextAlign('left');
      ctx.fillText('微信支付', wechatX + 60, wechatY + 15);
      
      // 9. 绘制信用卡图标和文字
      // 信用卡图标（简化版：橙色圆角矩形）
      const cardX = 450;
      const cardY = bottomY + 80;
      const cardWidth = 80;
      const cardHeight = 50;
      const cardRadius = 8;
      
      ctx.beginPath();
      ctx.moveTo(cardX + cardRadius, cardY);
      ctx.lineTo(cardX + cardWidth - cardRadius, cardY);
      ctx.arcTo(cardX + cardWidth, cardY, cardX + cardWidth, cardY + cardRadius, cardRadius);
      ctx.lineTo(cardX + cardWidth, cardY + cardHeight - cardRadius);
      ctx.arcTo(cardX + cardWidth, cardY + cardHeight, cardX + cardWidth - cardRadius, cardY + cardHeight, cardRadius);
      ctx.lineTo(cardX + cardRadius, cardY + cardHeight);
      ctx.arcTo(cardX, cardY + cardHeight, cardX, cardY + cardHeight - cardRadius, cardRadius);
      ctx.lineTo(cardX, cardY + cardRadius);
      ctx.arcTo(cardX, cardY, cardX + cardRadius, cardY, cardRadius);
      ctx.closePath();
      ctx.setFillStyle('#FFA500');
      ctx.fill();
      
      // 信用卡磁条
      ctx.setFillStyle('#FFFFFF');
      ctx.fillRect(cardX + 10, cardY + 10, 60, 8);
      
      // 信用卡文字
      ctx.setFillStyle('#333333');
      ctx.setFontSize(40);
      ctx.setTextAlign('left');
      ctx.fillText('信用卡', cardX + 100, cardY + 35);
      
      // 完成绘制
      ctx.draw(false, () => {
        setTimeout(() => {
          uni.canvasToTempFilePath({
            canvasId: 'paymentCodeCanvas',
            x: 0,
            y: 0,
            width: canvasWidth,
            height: canvasHeight,
            destWidth: canvasWidth,
            destHeight: canvasHeight,
            fileType: 'png',
            quality: 1,
            success: (res) => {
              resolve(res.tempFilePath);
            },
            fail: (err) => {
              console.error('[payment-qrcode] canvasToTempFilePath error:', err);
              reject(err);
            }
          }, this);
        }, 500);
      });
    },

    openSettings() {
      this.settingsPopupVisible = true;
    },
    
    closeSettings() {
      this.settingsPopupVisible = false;
    },
    
    saveSettings() {
      // 保存设置到本地存储
      try {
		  
		    // 判定值是否有变化
        if (uni.getStorageSync('paymentSettings') && this.enableWechatNickname === uni.getStorageSync('paymentSettings').enableWechatNickname) {
          this.closeSettings();
          return;
        }

        uni.setStorageSync('paymentSettings', {
          enableWechatNickname: this.enableWechatNickname
        });
        
        // 关闭弹窗
        this.closeSettings();
        
        // 重新生成二维码
        this.qrCodeLoading = true;
        this.$nextTick(() => {
          setTimeout(() => {
            this.generateQrCode();
          }, 100);
        });
        
        uni.showToast({
          title: '保存成功',
          icon: 'success'
        });
      } catch (err) {
        console.error('[payment-qrcode] save settings error:', err);
        uni.showToast({
          title: '保存失败',
          icon: 'none'
        });
      }
    },
    
    loadSettings() {
      // 加载保存的设置
      try {
        const settings = uni.getStorageSync('paymentSettings');
        if (settings) {
          this.enableWechatNickname = settings.enableWechatNickname !== undefined ? settings.enableWechatNickname : true;
        }
      } catch (err) {
        console.error('[payment-qrcode] load settings error:', err);
      }
    },

	navigatorTo(url) {
		uni.navigateTo({
			url
		})
	}
  }
};
</script>

<style scoped lang="scss">
.container {
  min-height: 100vh;
  background-color: #07C160;
  padding: 20rpx;
  box-sizing: border-box;
}

.main-content {
  width: 100%;
}

.card {
  background: #fff;
  border-radius: 16rpx;
  margin-bottom: 20rpx;
  overflow: hidden;
  box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.08);
}

.personal-card {
  .card-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 30rpx;
    border-bottom: 1rpx solid #f0f0f0;
    
    .header-title {
      font-size: 32rpx;
      font-weight: 500;
      color: #07C160;
    }
  }

  .bill-pay-banner {
    padding: 28rpx 30rpx 8rpx;
    text-align: center;
    .bill-pay-amount {
      display: block;
      font-size: 56rpx;
      font-weight: 600;
      color: #111;
      line-height: 1.2;
    }
    .bill-pay-order {
      display: block;
      margin-top: 12rpx;
      font-size: 24rpx;
      color: #666;
    }
    .bill-pay-tip {
      display: block;
      margin-top: 8rpx;
      font-size: 22rpx;
      color: #999;
    }
  }

  .card-body {
    padding: 40rpx 30rpx;
  }
}

.qrcode-container {
  width: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  margin-bottom: 40rpx;
  
  .qrcode-wrapper {
    position: relative;
    width: 400rpx;
    height: 400rpx;
    margin-bottom: 30rpx;
    
    .qrcode-image {
      width: 100%;
      height: 100%;
      image-rendering: pixelated;
      background: #fff;
    }
    
    .qrcode-placeholder {
      width: 100%;
      height: 100%;
      display: flex;
      align-items: center;
      justify-content: center;
      background: #f9f9f9;
      border-radius: 12rpx;
      color: #999;
      font-size: 28rpx;
    }
    
    .avatar-overlay {
      position: absolute;
      top: 50%;
      left: 50%;
      transform: translate(-50%, -50%);
      width: 100rpx;
      height: 100rpx;
      background: #fff;
      border-radius: 20rpx;
      padding: 8rpx;
      box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.1);
      
      .user-avatar {
        width: 100%;
        height: 100%;
		border-radius: 12rpx;
      }
    }
  }
  
  .action-buttons {
    display: flex;
    align-items: center;
    justify-content: center;
    
    .action-btn {
      padding: 20rpx 40rpx;
      
      .btn-text {
        font-size: 30rpx;
        color: #576b95;
      }
    }
    
    .divider {
      width: 2rpx;
      height: 40rpx;
      background: #e0e0e0;
    }
  }
}

.payment-methods {
  display: flex;
  justify-content: space-around;
  padding-top: 30rpx;
  border-top: 1rpx solid #f0f0f0;
  
  .method-item {
    display: flex;
    flex-direction: column;
    align-items: center;
    position: relative;
    
    .method-name {
      font-size: 26rpx;
      color: #333;
      margin-top: 12rpx;
    }
    
    .alipay-icon {
      display: flex;
      gap: 8rpx;
    }
    
    .go-open-badge {
      position: absolute;
      top: -10rpx;
      right: -20rpx;
      background: #ff5252;
      color: #fff;
      font-size: 20rpx;
      padding: 4rpx 12rpx;
      border-radius: 20rpx;
    }
  }
}

.options-card {
  background: #fff;
  border-radius: 16rpx;
  margin-bottom: 20rpx;
  overflow: hidden;
  box-shadow: 0 2rpx 12rpx rgba(0, 0, 0, 0.08);
  
  .option-item {
    display: flex;
    align-items: center;
    padding: 30rpx;
    
    .option-icon {
      width: 80rpx;
      height: 80rpx;
      border-radius: 50%;
      display: flex;
      align-items: center;
      justify-content: center;
      margin-right: 24rpx;
      
      &.orange {
        background: #FF9800;
      }
      
      &.green {
        background: #07C160;
      }
    }
    
    .option-content {
      flex: 1;
      display: flex;
      flex-direction: column;
      
      .option-title {
        font-size: 32rpx;
        font-weight: 500;
        color: #333;
        margin-bottom: 8rpx;
      }
      
      .option-desc {
        font-size: 26rpx;
        color: #999;
      }
    }
  }
  
  .divider-line {
    height: 1rpx;
    background: #f0f0f0;
    margin: 0 30rpx;
  }
}

.menu-card {
  background: rgba(255, 255, 255, 0.1);
  border-radius: 16rpx;
  padding: 20rpx 30rpx;
  
  .menu-item {
    display: flex;
    align-items: center;
    padding: 30rpx 0;
    
    &:not(:last-child) {
      border-bottom: 1rpx solid rgba(255, 255, 255, 0.2);
    }
    
    .menu-text {
      flex: 1;
      font-size: 32rpx;
      color: #fff;
      margin-left: 20rpx;
    }
    
    .menu-badge {
      font-size: 28rpx;
      color: rgba(255, 255, 255, 0.8);
      margin-right: 12rpx;
    }
  }
}

// 收款设置弹窗样式
.settings-popup {
  background: #fff;
  border-radius: 16rpx 16rpx 0 0;
  
  .popup-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 30rpx;
    border-bottom: 1rpx solid #f0f0f0;
    
    .popup-title {
      font-size: 34rpx;
      font-weight: 600;
      color: #333;
    }
  }
  
  .settings-content {
    padding: 20rpx 30rpx;
    
    .setting-item {
      padding: 30rpx 0;
      
      &.with-desc {
        display: flex;
        flex-direction: column;
        align-items: flex-start;
      }
      
      .setting-main {
        display: flex;
        align-items: center;
        width: 100%;
        margin-bottom: 12rpx;
        
        .setting-label {
          flex: 1;
          font-size: 32rpx;
          color: #333;
        }
      }
      
      .setting-value {
        font-size: 30rpx;
        color: #999;
      }
      
      .setting-desc {
        font-size: 26rpx;
        color: #999;
        margin-bottom: 20rpx;
        line-height: 1.5;
      }
    }
    
    .divider-line {
      height: 1rpx;
      background: #f0f0f0;
    }
  }
  
  .popup-footer {
    padding: 30rpx;
    
    .save-btn {
      width: 100%;
      height: 88rpx;
      background: #07C160;
      color: #fff;
      font-size: 32rpx;
      border-radius: 44rpx;
      border: none;
      
      &:active {
        background: #06ad56;
      }
    }
  }
}

// 隐藏Canvas，仅用于生成二维码
.hidden-canvas {
  position: fixed;
  left: -9999px;
  top: -9999px;
}
</style>