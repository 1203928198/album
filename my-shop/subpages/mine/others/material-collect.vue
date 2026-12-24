<template>
  <view class="material-collect">
    <!-- 顶部导航 -->
    <view class="header">
      <view class="title">素材采集工具</view>
    </view>
    
    <!-- 素材展示区域 -->
    <view class="material-preview" v-if="collectedMaterials.length > 0">
      <view class="preview-title">已采集素材</view>
      <scroll-view class="material-list" scroll-x>
        <view 
          class="material-item" 
          v-for="(item, index) in collectedMaterials" 
          :key="index"
          @click="previewMaterial(item)"
        >
          <image 
            v-if="item.type === 'image'" 
            :src="item.content" 
            mode="aspectFill"
            class="material-image"
          />
          <view v-else class="material-text">
            <text class="link-text">{{item.content}}</text>
          </view>
          <view class="material-delete" @click.stop="deleteMaterial(index)">
            <uni-icons type="close" size="16" color="#fff"></uni-icons>
          </view>
        </view>
      </scroll-view>
    </view>
    
    <!-- 功能入口 -->
    <view class="function-list">
      <!-- <view class="function-card" @click="showGuide('wechat')"> -->
      <view class="function-card" @click="handleClick">
        <uni-icons type="weixin" size="30" color="#09BB07"></uni-icons>
        <text class="name">微信素材采集</text>
      </view>
<!--       
      <view class="function-card" @click="showGuide('weibo')">
        <uni-icons type="weibo" size="30" color="#E6162D"></uni-icons>
        <text class="name">微博内容采集</text>
      </view>
      
      <view class="function-card" @click="showGuide('taobao')">
        <uni-icons type="shop" size="30" color="#FF5000"></uni-icons>
        <text class="name">电商商品采集</text>
      </view>
      
      <view class="function-card" @click="showGuide('custom')">
        <uni-icons type="link" size="30" color="#1989fa"></uni-icons>
        <text class="name">自定义网址采集</text>
      </view> -->
    </view>
    
    <!-- 采集步骤弹窗 -->
    <uni-popup ref="guidePopup" type="center">
      <view class="guide-popup">
        <view class="popup-header">
          <text class="popup-title">{{currentGuide.title}}采集指南</text>
          <uni-icons 
            type="closeempty" 
            size="24" 
            color="#999" 
            @click="closeGuide"
          ></uni-icons>
        </view>
        
        <scroll-view class="popup-content" scroll-y>
          <view class="step-item" v-for="(step, index) in currentGuide.steps" :key="index">
            <view class="step-header">
              <uni-icons type="circle" size="16" :color="index === 0 ? '#1989fa' : '#ddd'"></uni-icons>
              <text class="step-num">步骤{{index + 1}}</text>
            </view>
            <text class="step-desc">{{step}}</text>
          </view>
          
          <!-- 网址输入框 -->
          <view class="url-input" v-if="showUrlInput">
            <input 
              type="text" 
              v-model="inputUrl"
              placeholder="请输入要采集的网址"
              placeholder-class="placeholder"
            />
          </view>
          
          <!-- 微信图片上传 -->
          <view class="wechat-upload" v-if="currentGuide.type === 'wechat'">
            <button class="upload-btn" @click="chooseImage">选择图片</button>
            <view class="image-preview" v-if="tempImagePath">
              <image :src="tempImagePath" mode="aspectFit" class="preview-image"></image>
            </view>
          </view>
          
          <button class="confirm-btn" @click="confirmCollect">开始采集</button>
        </scroll-view>
      </view>
    </uni-popup>
    
    <!-- 素材预览弹窗 -->
    <uni-popup ref="previewPopup" type="center">
      <view class="preview-popup">
        <image 
          v-if="previewMaterialData.type === 'image'" 
          :src="previewMaterialData.content" 
          mode="widthFix"
          class="preview-content"
        />
        <view v-else class="preview-text">
          <text>{{previewMaterialData.content}}</text>
        </view>
        <view class="preview-close" @click="closePreview">
          <uni-icons type="closeempty" size="28" color="#fff"></uni-icons>
        </view>
      </view>
    </uni-popup>
  </view>
</template>

<script>
import uniPopup from '@/components/UniPopupLite/UniPopupLite.vue'
import uniIcons from '@/components/UniIconsLite/UniIconsLite.vue'

export default {
  components: { uniPopup, uniIcons },
  data() {
    return {
      currentGuide: {
        title: '',
        steps: [],
        type: ''
      },
      showUrlInput: false,
      inputUrl: '',
      tempImagePath: '',
      collectedMaterials: [],
      previewMaterialData: {
        type: '',
        content: ''
      },
      guides: {
        wechat: {
          title: '微信',
          steps: [
            '在微信中找到需要采集的图片',
            '点击下方按钮选择图片',
            '确认后图片将保存到素材库',
            '可在上方查看已采集的素材'
          ],
          type: 'wechat'
        },
        weibo: {
          title: '微博',
          steps: [
            '复制微博内容页面的链接',
            '粘贴到下方输入框中',
            '系统将解析内容信息',
            '确认后保存到素材库'
          ],
          needUrl: true,
          type: 'link'
        },
        taobao: {
          title: '电商',
          steps: [
            '复制商品详情页链接',
            '粘贴到下方输入框中',
            '系统将解析商品数据',
            '确认后保存到素材库'
          ],
          needUrl: true,
          type: 'link'
        },
        custom: {
          title: '网址',
          steps: [
            '复制您想采集的网页链接',
            '确保该网页允许内容采集',
            '粘贴到下方输入框中',
            '系统将尝试解析网页内容'
          ],
          needUrl: true,
          type: 'link'
        }
      }
    }
  },
  methods: {
    handleClick(){
uni.navigateTo({
  url: '/subpages/mine/others/WechatBusinessAlbum'
})
    },
    showGuide(type) {
      this.currentGuide = {...this.guides[type], type}
      this.showUrlInput = this.guides[type].needUrl || false
      this.tempImagePath = ''
      this.inputUrl = ''
      this.$refs.guidePopup.open()
    },
    
    closeGuide() {
      this.$refs.guidePopup.close()
      this.inputUrl = ''
      this.tempImagePath = ''
    },
    
    chooseImage() {
      uni.chooseImage({
        count: 1,
        sizeType: ['compressed'],
        sourceType: ['album'],
        success: (res) => {
          this.tempImagePath = res.tempFilePaths[0]
        }
      })
    },
    
    confirmCollect() {
      if (this.currentGuide.type === 'wechat') {
        if (!this.tempImagePath) {
          uni.showToast({
            title: '请选择要采集的图片',
            icon: 'none'
          })
          return
        }
        
        this.collectImage(this.tempImagePath)
      } else {
        if (!this.inputUrl.trim()) {
          uni.showToast({
            title: '请输入有效网址',
            icon: 'none'
          })
          return
        }
        
        if (!this.isValidUrl(this.inputUrl)) {
          uni.showToast({
            title: '请输入正确的网址格式',
            icon: 'none'
          })
          return
        }
        
        this.collectLink(this.inputUrl)
      }
    },
    
    collectImage(imagePath) {
      uni.showLoading({
        title: '采集中...'
      })
      
      // 模拟上传过程
      setTimeout(() => {
        this.collectedMaterials.unshift({
          type: 'image',
          content: imagePath
        })
        
        uni.hideLoading()
        this.closeGuide()
        uni.showToast({
          title: '图片采集成功',
          icon: 'success'
        })
      }, 1000)
    },
    
    collectLink(url) {
      uni.showLoading({
        title: '采集中...'
      })
      
      // 模拟采集过程
      setTimeout(() => {
        this.collectedMaterials.unshift({
          type: 'link',
          content: url
        })
        
        uni.hideLoading()
        this.closeGuide()
        uni.showToast({
          title: '链接采集成功',
          icon: 'success'
        })
      }, 1500)
    },
    
    previewMaterial(material) {
      this.previewMaterialData = material
      this.$refs.previewPopup.open()
    },
    
    closePreview() {
      this.$refs.previewPopup.close()
    },
    
    deleteMaterial(index) {
      uni.showModal({
        title: '提示',
        content: '确定要删除这个素材吗？',
        success: (res) => {
          if (res.confirm) {
            this.collectedMaterials.splice(index, 1)
            uni.showToast({
              title: '删除成功',
              icon: 'success'
            })
          }
        }
      })
    },
    
    isValidUrl(url) {
      const pattern = /^(https?:\/\/)?([\da-z\.-]+)\.([a-z\.]{2,6})([\/\w \.-]*)*\/?$/
      return pattern.test(url)
    }
  }
}
</script>

<style scoped>
.material-collect {
  padding: 20rpx;
  background-color: #f0f4f7;
  min-height: 100vh;
}

.header {
  color: #000;
  font-weight: 600;
  font-size: 20px;
  position: relative;
  margin: 20rpx 20rpx 60rpx 20rpx;
}

/* .header:after {
  content: "";
  display: inline-block;
  width: 210rpx;
  height: 10rpx;
  position: absolute;
  bottom: -6rpx;
  left: 0;
  background: red;
} */

.title {
  font-size: 36rpx;
  font-weight: bold;
  color: #333;
}

.material-preview {
  background-color: #fff;
  border-radius: 12rpx;
  padding: 20rpx;
  margin-bottom: 20rpx;
}

.preview-title {
  font-size: 30rpx;
  color: #333;
  margin-bottom: 20rpx;
  font-weight: bold;
}

.material-list {
  white-space: nowrap;
  width: 100%;
}

.material-item {
  display: inline-flex;
  position: relative;
  width: 150rpx;
  height: 150rpx;
  margin-right: 20rpx;
  border-radius: 8rpx;
  overflow: hidden;
}

.material-image {
  width: 100%;
  height: 100%;
}

.material-text {
  width: 100%;
  height: 100%;
  background-color: #f0f0f0;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 10rpx;
  box-sizing: border-box;
}

.link-text {
  font-size: 24rpx;
  color: #1989fa;
  word-break: break-all;
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
  text-overflow: ellipsis;
}

.material-delete {
  position: absolute;
  top: 0;
  right: 0;
  width: 40rpx;
  height: 40rpx;
  background-color: rgba(0, 0, 0, 0.5);
  border-radius: 0 0 0 8rpx;
  display: flex;
  align-items: center;
  justify-content: center;
}

.function-list {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  padding: 0 20rpx;
  margin-top: 20rpx;
}

.function-card {
  width: 48%;
  background-color: #fff;
  border-radius: 16rpx;
  padding: 30rpx 20rpx;
  margin-bottom: 20rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.05);
}

.name {
  font-size: 28rpx;
  color: #333;
  margin-top: 15rpx;
}

.guide-popup {
  width: 80vw;
  max-width: 600rpx;
  background-color: #fff;
  border-radius: 16rpx;
  overflow: hidden;
}

.popup-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 25rpx 30rpx;
  box-sizing: border-box;
  border-bottom: 1rpx solid #f0f0f0;
}

.popup-title {
  font-size: 32rpx;
  font-weight: bold;
  color: #333;
}

.popup-content {
  max-height: 60vh;
  padding: 30rpx;
  box-sizing: border-box;
}

.step-item {
  margin-bottom: 30rpx;
}

.step-header {
  display: flex;
  align-items: center;
  margin-bottom: 10rpx;
}

.step-num {
  font-size: 28rpx;
  color: #333;
  margin-left: 10rpx;
}

.step-desc {
  font-size: 26rpx;
  color: #666;
  line-height: 1.6;
  padding-left: 26rpx;
}

.url-input {
  margin-top: 40rpx;
}

.url-input input {
  /* width: 100%; */
  height: 80rpx;
  padding: 0 20rpx;
  background-color: #f7f7f7;
  border-radius: 8rpx;
  font-size: 28rpx;
  margin-bottom: 20rpx;
}

.wechat-upload {
  margin-top: 30rpx;
}

.upload-btn {
  background-color: #f0f0f0;
  color: #333;
  font-size: 28rpx;
  height: 80rpx;
  line-height: 80rpx;
  border-radius: 8rpx;
  margin-bottom: 20rpx;
}

.upload-btn::after {
  border: none;
}

.image-preview {
  width: 100%;
  height: 200rpx;
  margin-bottom: 20rpx;
}

.preview-image {
  width: 100%;
  height: 100%;
}

.confirm-btn {
  background-color: #1989fa;
  color: white;
  font-size: 28rpx;
  height: 80rpx;
  line-height: 80rpx;
  border-radius: 8rpx;
  margin-top: 20rpx;
}

.confirm-btn::after {
  border: none;
}

.preview-popup {
  width: 80vw;
  max-width: 600rpx;
  position: relative;
}

.preview-content {
  width: 100%;
  max-height: 70vh;
}

.preview-text {
  padding: 40rpx;
  background-color: #fff;
  border-radius: 12rpx;
  max-height: 60vh;
  overflow-y: auto;
}

.preview-close {
  position: absolute;
  top: 20rpx;
  right: 20rpx;
  width: 60rpx;
  height: 60rpx;
  background-color: rgba(0, 0, 0, 0.5);
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
