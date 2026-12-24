<template>
  <view class="container">
    <!-- 顶部导航栏 -->
    <view class="nav-bar" :style="{'padding-top':statusBarHeight+'px'}">
      <view class="nav-content">
        <view class="back-btn" @click="handleBack">
          <u-icon color="#fff" name="arrow-left" size="45"></u-icon>
        </view>
        <view class="nav-title">店铺主体认证(个人)</view>
      </view>
    </view>

    <!-- 进度条 -->
    <view class="progress-container">
      <view class="progress-bar">
        <view 
          class="progress-item" 
          v-for="(item, index) in progressSteps" 
          :key="index"
          :class="{
            'active': currentStep >= index + 1,
            'current': currentStep === index + 1
          }"
          @click="changeStep(index + 1)"
        >
          <view class="step-number">{{ index + 1 }}</view>
          <view class="step-title">{{ item }}</view>
        </view>
      </view>
    </view>

    <!-- 内容区域 -->
    <scroll-view scroll-y class="content" :scroll-with-animation="true" :enhanced="true" :show-scrollbar="false">
      <!-- 基本信息 -->
      <view v-show="currentStep === 1" class="form-container">
        <view class="section">
          <view class="section-title">个人信息</view>
          <view class="form-item">
            <view class="form-label">姓名</view>
            <input class="form-input" placeholder="请填写姓名" v-model="realName" />
          </view>
          <view class="form-item">
            <view class="form-label">身份证号码</view>
            <input class="form-input" placeholder="请填写身份证号码" v-model="idCardNumber" />
          </view>
          <view class="form-item">
            <view class="form-label">手机号</view>
            <input class="form-input" placeholder="请填写手机号" v-model="contactMobileNo" type="number" />
          </view>
          <view class="form-item">
            <view class="form-label">电子邮箱</view>
            <input class="form-input" placeholder="请填写电子邮箱" v-model="contactEmail" />
          </view>
        </view>

        <view class="section">
          <view class="section-title">经营信息</view>
          <view class="form-item">
            <view class="form-label">商户名称</view>
            <input class="form-input" placeholder="请填写商户名称" v-model="regName" />
          </view>
          <view class="form-item">
            <view class="form-label">所属行业</view>
            <input class="form-input" placeholder="请填写所属行业" v-model="mcc" />
          </view>
          <view class="form-item">
            <view class="form-label">经营区</view>
            <picker mode="region" @change="onRegionChange" :value="region">
              <view class="picker">
                <text>{{region.length ? region.join(' ') : '请选择经营区'}}</text>
                <uni-icons type="arrowright" size="16" color="#999"></uni-icons>
              </view>
            </picker>
          </view>
          <view class="form-item">
            <view class="form-label">详细地址</view>
            <input class="form-input" placeholder="请填写详细地址" v-model="detailAddr" />
          </view>
        </view>
      </view>

      <!-- 身份证信息 -->
      <view v-show="currentStep === 2" class="form-container">
        <view class="section">
          <view class="section-title">身份证信息</view>
          <view class="form-item">
            <view class="form-label">身份证地址</view>
            <input class="form-input" placeholder="请填写身份证地址" v-model="legalAddr" />
          </view>
          <view class="form-item">
            <view class="form-label">证件有效期</view>
            <view class="date-range">
              <picker mode="date" :value="legalCertBeginDate" @change="onCertBeginDateChange">
                <view class="date-picker">{{legalCertBeginDate || '开始日期'}}</view>
              </picker>
              <text>至</text>
              <picker mode="date" :value="legalCertEndDate" @change="onCertEndDateChange">
                <view class="date-picker">{{legalCertEndDate || '结束日期'}}</view>
              </picker>
            </view>
          </view>
        </view>

        <view class="section">
          <view class="section-title">身份证照片</view>
          <view class="photo-upload-tips">请上传身份证正反面照片</view>
          <view class="photo-upload">
            <view class="upload-item">
              <view class="upload-box" @click="uploadIdCardFront">
                <image v-if="legalCertFrontPic" :src="legalCertFrontPic" class="id-card-image" mode="aspectFill"></image>
                <view v-else class="upload-placeholder">
                  <uni-icons type="plusempty" size="28" color="#ccc"></uni-icons>
                  <text class="upload-tip">身份证人像面</text>
                </view>
                <view v-if="legalCertFrontPic" class="delete-icon" @click.stop="deleteImage('front')">
                  <uni-icons type="closeempty" size="20" color="#fff"></uni-icons>
                </view>
              </view>
            </view>
            <view class="upload-item">
              <view class="upload-box" @click="uploadIdCardBack">
                <image v-if="legalCertBackPic" :src="legalCertBackPic" class="id-card-image" mode="aspectFill"></image>
                <view v-else class="upload-placeholder">
                  <uni-icons type="plusempty" size="28" color="#ccc"></uni-icons>
                  <text class="upload-tip">身份证国徽面</text>
                </view>
                <view v-if="legalCertBackPic" class="delete-icon" @click.stop="deleteImage('back')">
                  <uni-icons type="closeempty" size="20" color="#fff"></uni-icons>
                </view>
              </view>
            </view>
          </view>
        </view>
      </view>

      <!-- 结算账户 -->
      <view v-show="currentStep === 3" class="form-container">
        <view class="section">
          <view class="section-title">结算账户信息</view>
          <view class="form-item">
            <view class="form-label">银行卡户名</view>
            <input class="form-input" placeholder="请填写银行卡户名" v-model="cardInfo.cardName" />
          </view>
          <view class="form-item">
            <view class="form-label">银行卡号</view>
            <input class="form-input" placeholder="请填写银行卡号" v-model="cardInfo.cardNo" type="number" />
          </view>
          <view class="form-item">
            <view class="form-label">开户银行</view>
            <input class="form-input" placeholder="请填写开户银行" v-model="cardInfo.bankName" />
          </view>
          <view class="form-item">
            <view class="form-label">银行所在市</view>
            <input class="form-input" placeholder="请填写银行所在市" v-model="cardInfo.areaId" />
          </view>
        </view>

        <view class="section">
          <view class="section-title">银行卡照片</view>
          <view class="photo-upload-tips">请上传银行卡正面照片</view>
          <view class="photo-upload">
            <view class="upload-item single">
              <view class="upload-box" @click="uploadSettleCardFront">
                <image v-if="settleCardFrontPic" :src="settleCardFrontPic" class="id-card-image" mode="aspectFill"></image>
                <view v-else class="upload-placeholder">
                  <uni-icons type="plusempty" size="28" color="#ccc"></uni-icons>
                  <text class="upload-tip">银行卡正面照片</text>
                </view>
                <view v-if="settleCardFrontPic" class="delete-icon" @click.stop="deleteImage('settleFront')">
                  <uni-icons type="closeempty" size="20" color="#fff"></uni-icons>
                </view>
              </view>
            </view>
          </view>
        </view>
      </view>

      <!-- 其他信息 -->
      <view v-show="currentStep === 4" class="form-container">
        <view class="section">
          <view class="section-title">其他信息</view>
          <view class="form-item">
            <view class="form-label">上级商户汇付ID</view>
            <input class="form-input" placeholder="请填写上级商户汇付ID" v-model="headHuifuId" />
          </view>
          <view class="form-item">
            <view class="form-label">直属渠道号</view>
            <input class="form-input" placeholder="请填写直属渠道号" v-model="upperHuifuId" />
          </view>
          <view class="form-item">
            <view class="form-label">场景类型</view>
            <input class="form-input" placeholder="请填写场景类型" v-model="sceneType" />
          </view>
        </view>

        <view class="section">
          <view class="section-title">店铺照片(选填)</view>
          <view class="photo-upload-grid">
            <view class="grid-item" v-for="(item, index) in storePhotos" :key="index">
              <view class="photo-title">{{item.title}}</view>
              <view class="upload-box" @click="uploadStorePhoto(index)">
                <image v-if="item.url" :src="item.url" class="store-image" mode="aspectFill"></image>
                <view v-else class="upload-placeholder">
                  <uni-icons type="plusempty" size="28" color="#ccc"></uni-icons>
                </view>
                <view v-if="item.url" class="delete-icon" @click.stop="deleteStorePhoto(index)">
                  <uni-icons type="closeempty" size="20" color="#fff"></uni-icons>
                </view>
              </view>
            </view>
          </view>
        </view>
      </view>
    </scroll-view>

    <!-- 底部按钮 -->
    <view class="footer" :class="{'footer-safe': isIPhoneX}">
      <view class="btn-group">
        <button class="prev-btn" @click="prevStep" v-if="currentStep > 1">上一步</button>
        <button class="next-btn" @click="nextStep" v-if="currentStep < 4">下一步</button>
        <button class="submit-btn" @click="submitForm" v-if="currentStep === 4" :loading="isSubmitting">提交申请</button>
      </view>
    </view>
  </view>
</template>

<script>
  import provincesData from '@/utils/provinces.js'
  import baseURL from '../../utils/BaseUrl.js'
  import { validateIdCard, validatePhone } from '@/utils/validate.js'

  export default {
    data() {
      return {
        statusBarHeight: 0,
        navBarHeight: 44,
        isIPhoneX: false,
        currentStep: 1,
        progressSteps: ['基本信息', '身份证信息', '结算账户', '其他信息'],
        isSubmitting: false,
        
        // 表单数据
        realName: '',
        idCardNumber: '',
        contactMobileNo: '',
        contactEmail: '',
        regName: '',
        mcc: '',
        region: [],
        detailAddr: '',
        legalAddr: '',
        legalCertBeginDate: '',
        legalCertEndDate: '',
        legalCertFrontPic: '',
        legalCertBackPic: '',
        cardInfo: {
          cardName: '',
          cardNo: '',
          bankName: '',
          areaId: ''
        },
        settleCardFrontPic: '',
        headHuifuId: '',
        upperHuifuId: '',
        sceneType: '',
        storePhotos: [
          { title: '门头照片', url: '', field: 'storeHeaderPic' },
          { title: '店内照片', url: '', field: 'storeIndoorPic' },
          { title: '收银台照片', url: '', field: 'storeCashierDeskPic' }
        ]
      }
    },
    onLoad() {
      this.checkIPhoneX()
      this.initNavBar()
      this.initFormData()
    },
    methods: {
      initNavBar() {
        const systemInfo = uni.getSystemInfoSync()
        this.statusBarHeight = systemInfo.statusBarHeight || 0
      },
      checkIPhoneX() {
        const systemInfo = uni.getSystemInfoSync()
        this.isIPhoneX = /iphone x|iphone 11|iphone 12|iphone 13/i.test(systemInfo.model.toLowerCase())
      },
      initFormData() {
        // 初始化表单数据
        const today = new Date()
        this.legalCertBeginDate = `${today.getFullYear()}-${(today.getMonth()+1).toString().padStart(2, '0')}-${today.getDate().toString().padStart(2, '0')}`
      },
      handleBack() {
        if (this.currentStep > 1) {
          this.currentStep--
        } else {
          uni.navigateBack()
        }
      },
      changeStep(step) {
        if (step < this.currentStep) {
          this.currentStep = step
        }
      },
      prevStep() {
        if (this.currentStep > 1) {
          this.currentStep--
        }
      },
      nextStep() {
        if (this.validateCurrentStep()) {
          this.currentStep++
        }
      },
      validateCurrentStep() {
        // 验证当前步骤的表单
        switch (this.currentStep) {
          case 1:
            if (!this.realName) {
              uni.showToast({ title: '请填写姓名', icon: 'none' })
              return false
            }
            if (!this.idCardNumber || !validateIdCard(this.idCardNumber)) {
              uni.showToast({ title: '请填写正确的身份证号码', icon: 'none' })
              return false
            }
            if (!this.contactMobileNo || !validatePhone(this.contactMobileNo)) {
              uni.showToast({ title: '请填写正确的手机号', icon: 'none' })
              return false
            }
            if (!this.regName) {
              uni.showToast({ title: '请填写商户名称', icon: 'none' })
              return false
            }
            break
          case 2:
            if (!this.legalCertFrontPic || !this.legalCertBackPic) {
              uni.showToast({ title: '请上传身份证正反面照片', icon: 'none' })
              return false
            }
            break
          case 3:
            if (!this.cardInfo.cardNo) {
              uni.showToast({ title: '请填写银行卡号', icon: 'none' })
              return false
            }
            if (!this.settleCardFrontPic) {
              uni.showToast({ title: '请上传银行卡正面照片', icon: 'none' })
              return false
            }
            break
        }
        return true
      },
      onRegionChange(e) {
        this.region = e.detail.value
      },
      onCertBeginDateChange(e) {
        this.legalCertBeginDate = e.detail.value
      },
      onCertEndDateChange(e) {
        this.legalCertEndDate = e.detail.value
      },
      async uploadIdCardFront() {
        await this.chooseImage('legalCertFrontPic')
      },
      async uploadIdCardBack() {
        await this.chooseImage('legalCertBackPic')
      },
      async uploadSettleCardFront() {
        await this.chooseImage('settleCardFrontPic')
      },
      async uploadStorePhoto(index) {
        const res = await this.chooseImage('temp')
        if (res) {
          this.storePhotos[index].url = res
        }
      },
      deleteImage(type) {
        if (type === 'front') {
          this.legalCertFrontPic = ''
        } else if (type === 'back') {
          this.legalCertBackPic = ''
        } else if (type === 'settleFront') {
          this.settleCardFrontPic = ''
        }
      },
      deleteStorePhoto(index) {
        this.storePhotos[index].url = ''
      },
      async chooseImage(field) {
        try {
          const res = await uni.chooseImage({
            count: 1,
            sizeType: ['compressed'],
            sourceType: ['album', 'camera'],
            // #ifdef H5
            accept: 'image/*',
            // #endif
          })

          if (res.tempFilePaths.length > 0) {
            const tempFilePath = res.tempFilePaths[0]
            const compressedRes = await this.compressImage(tempFilePath)
            
            if (field !== 'temp') {
              this[field] = compressedRes
            }
            
            return compressedRes
          }
        } catch (error) {
          console.error('选择图片失败:', error)
          uni.showToast({
            title: '选择图片失败',
            icon: 'none'
          })
        }
        return null
      },
      compressImage(tempFilePath) {
        return new Promise((resolve) => {
          // #ifdef MP-WEIXIN
          uni.compressImage({
            src: tempFilePath,
            quality: 80,
            success: (res) => {
              resolve(res.tempFilePath)
            },
            fail: () => {
              resolve(tempFilePath)
            }
          })
          // #endif
          // #ifndef MP-WEIXIN
          resolve(tempFilePath)
          // #endif
        })
      },
      async submitForm() {
        if (!this.validateCurrentStep() || this.isSubmitting) return
        
        this.isSubmitting = true
        
        try {
          // 上传所有图片
          const uploadTasks = []
          
          if (this.legalCertFrontPic) {
            uploadTasks.push(this.uploadFile(this.legalCertFrontPic, 'legalCertFrontPic'))
          }
          if (this.legalCertBackPic) {
            uploadTasks.push(this.uploadFile(this.legalCertBackPic, 'legalCertBackPic'))
          }
          if (this.settleCardFrontPic) {
            uploadTasks.push(this.uploadFile(this.settleCardFrontPic, 'settleCardFrontPic'))
          }
          
          // 上传店铺照片
          for (const photo of this.storePhotos) {
            if (photo.url) {
              uploadTasks.push(this.uploadFile(photo.url, photo.field))
            }
          }
          
          // 等待所有图片上传完成
          const uploadResults = await Promise.all(uploadTasks)
          
          // 构建表单数据
          const formData = {
            realName: this.realName,
            idCardNumber: this.idCardNumber,
            contactMobileNo: this.contactMobileNo,
            contactEmail: this.contactEmail,
            regName: this.regName,
            mcc: this.mcc,
            districtId: this.region.join(','),
            detailAddr: this.detailAddr,
            legalAddr: this.legalAddr,
            legalCertBeginDate: this.legalCertBeginDate,
            legalCertEndDate: this.legalCertEndDate,
            cardInfo: JSON.stringify(this.cardInfo),
            headHuifuId: this.headHuifuId,
            upperHuifuId: this.upperHuifuId,
            sceneType: this.sceneType,
            extendInfo: {},
            extendInfos: {}
          }
          
          // 添加上传的图片ID到表单数据
          uploadResults.forEach(result => {
            formData[result.field] = result.fileId
          })
          
          // 提交表单
          const response = await this.$post('/comm/merchant/indv', formData, {
            loadingText: '提交中...'
          })
          
          console.log('提交成功', response)
          uni.showToast({
            title: '提交成功',
            icon: 'success'
          })
          
          setTimeout(() => {
            uni.switchTab({
              url: "/pages/index/index",
            })
          }, 1500)
          
        } catch (error) {
          console.error('提交失败:', error)
          uni.showToast({
            title: '提交失败，请重试',
            icon: 'none'
          })
        } finally {
          this.isSubmitting = false
        }
      },
      uploadFile(filePath, field) {
        return new Promise((resolve, reject) => {
          // 使用本地文件上传接口，返回完整URL
          const url = '/local-file/upload?path=pictures'
          uni.uploadFile({
            url: baseURL + url,
            filePath,
            name: 'file',
            success: (res) => {
              const result = JSON.parse(res.data)
              if (res.statusCode === 200 && result.data && result.data.fileUrl) {
                // 返回完整的文件访问URL
                resolve({ field, fileId: result.data.fileUrl })
              } else {
                reject(new Error(result.message || res.errMsg))
              }
            },
            fail: (err) => {
              reject(err)
            }
          })
        })
      }
    }
  }
</script>

<style lang="scss" scoped>
  /* 样式部分与企业版相同，可以根据需要微调 */
  .container {
    display: flex;
    flex-direction: column;
    height: 100vh;
    background-color: #f7f7f7;
    box-sizing: border-box;
  }

  .nav-bar {
    background-color: #09b9a6;
    color: #fff;
    
    .nav-content {
      display: flex;
      justify-content: center;
      align-items: center;
      padding: 30rpx;
      position: relative;
      height: 44px;
      
      .back-btn {
        position: absolute;
        left: 30rpx;
        display: flex;
        align-items: center;
      }
      
      .nav-title {
        font-size: 36rpx;
        font-weight: bold;
      }
    }
  }

  .progress-container {
    padding: 20rpx 30rpx;
    background-color: #fff;
    
    .progress-bar {
      display: flex;
      justify-content: space-between;
      align-items: center;
      position: relative;
      
      &::before {
        content: '';
        position: absolute;
        top: 50%;
        left: 30rpx;
        right: 30rpx;
        height: 4rpx;
        background-color: #eee;
        z-index: 1;
      }
      
      .progress-item {
        display: flex;
        flex-direction: column;
        align-items: center;
        z-index: 2;
        position: relative;
        
        .step-number {
          width: 50rpx;
          height: 50rpx;
          border-radius: 50%;
          background-color: #eee;
          color: #999;
          display: flex;
          justify-content: center;
          align-items: center;
          font-size: 28rpx;
          margin-bottom: 10rpx;
          border: 2rpx solid #eee;
        }
        
        .step-title {
          font-size: 24rpx;
          color: #999;
          white-space: nowrap;
        }
        
        &.active {
          .step-number {
            background-color: #09b9a6;
            color: #fff;
            border-color: #09b9a6;
          }
          
          .step-title {
            color: #09b9a6;
          }
        }
        
        &.current {
          .step-number {
            border: 2rpx solid #09b9a6;
            background-color: #fff;
            color: #09b9a6;
          }
        }
      }
    }
  }

  .content {
    flex: 1;
    overflow: hidden;
    padding: 20rpx;
    box-sizing: border-box;
    
    /* #ifdef H5 */
    ::v-deep ::-webkit-scrollbar {
      display: none;
      width: 0 !important;
      height: 0 !important;
      -webkit-appearance: none;
      background: transparent;
    }
    /* #endif */
  }

  .form-container {
    padding-bottom: 120rpx;
  }

  .section {
    margin-bottom: 20rpx;
    background-color: #fff;
    border-radius: 12rpx;
    padding: 30rpx;
    
    .section-title {
      font-size: 32rpx;
      font-weight: bold;
      margin-bottom: 30rpx;
      color: #333;
      position: relative;
      padding-left: 20rpx;
      
      &::before {
        content: '';
        position: absolute;
        left: 0;
        top: 50%;
        transform: translateY(-50%);
        width: 8rpx;
        height: 30rpx;
        background-color: #09b9a6;
        border-radius: 4rpx;
      }
    }
  }

  .form-item {
    margin-bottom: 30rpx;
    
    .form-label {
      font-size: 28rpx;
      color: #666;
      margin-bottom: 15rpx;
    }
    
    .form-input {
      height: 80rpx;
      font-size: 30rpx;
      border: 1rpx solid #eee;
      border-radius: 8rpx;
      padding: 0 20rpx;
      background-color: #f9f9f9;
    }
    
    .picker {
      height: 80rpx;
      line-height: 80rpx;
      font-size: 30rpx;
      border: 1rpx solid #eee;
      border-radius: 8rpx;
      padding: 0 20rpx;
      background-color: #f9f9f9;
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
    
    .date-range {
      display: flex;
      align-items: center;
      
      .date-picker {
        flex: 1;
        height: 80rpx;
        line-height: 80rpx;
        font-size: 30rpx;
        border: 1rpx solid #eee;
        border-radius: 8rpx;
        padding: 0 20rpx;
        background-color: #f9f9f9;
        text-align: center;
        color: #999;
      }
      
      text {
        margin: 0 20rpx;
        color: #666;
      }
    }
  }

  .photo-upload-tips {
    font-size: 24rpx;
    color: #999;
    margin-bottom: 20rpx;
  }

  .photo-upload {
    display: flex;
    justify-content: space-between;
    
    .upload-item {
      width: 48%;
      
      &.single {
        width: 100%;
      }
      
      .upload-box {
        height: 200rpx;
        border: 1rpx dashed #ccc;
        border-radius: 8rpx;
        display: flex;
        justify-content: center;
        align-items: center;
        background-color: #f9f9f9;
        position: relative;
        overflow: hidden;
        
        .id-card-image {
          width: 100%;
          height: 100%;
        }
        
        .upload-placeholder {
          display: flex;
          flex-direction: column;
          align-items: center;
          
          .upload-tip {
            font-size: 24rpx;
            color: #999;
            margin-top: 10rpx;
          }
        }
        
        .delete-icon {
          position: absolute;
          top: 10rpx;
          right: 10rpx;
          width: 40rpx;
          height: 40rpx;
          background-color: rgba(0, 0, 0, 0.5);
          border-radius: 50%;
          display: flex;
          justify-content: center;
          align-items: center;
        }
      }
    }
  }

  .photo-upload-grid {
    display: flex;
    flex-wrap: wrap;
    margin: -10rpx;
    
    .grid-item {
      width: 33.33%;
      padding: 10rpx;
      box-sizing: border-box;
      
      .photo-title {
        font-size: 24rpx;
        color: #666;
        text-align: center;
        margin-bottom: 10rpx;
      }
      
      .upload-box {
        height: 180rpx;
        border: 1rpx dashed #ccc;
        border-radius: 8rpx;
        display: flex;
        justify-content: center;
        align-items: center;
        background-color: #f9f9f9;
        position: relative;
        overflow: hidden;
        
        .store-image {
          width: 100%;
          height: 100%;
        }
        
        .delete-icon {
          position: absolute;
          top: 10rpx;
          right: 10rpx;
          width: 40rpx;
          height: 40rpx;
          background-color: rgba(0, 0, 0, 0.5);
          border-radius: 50%;
          display: flex;
          justify-content: center;
          align-items: center;
        }
      }
    }
  }

  .footer {
    padding: 20rpx 30rpx;
    background-color: #fff;
    border-top: 1rpx solid #eee;
    
    &.footer-safe {
      padding-bottom: constant(safe-area-inset-bottom);
      padding-bottom: env(safe-area-inset-bottom);
    }
    
    .btn-group {
      display: flex;
      justify-content: space-between;
      
      button {
        flex: 1;
        height: 90rpx;
        line-height: 90rpx;
        font-size: 32rpx;
        border-radius: 8rpx;
        
        &.prev-btn {
          background-color: #f8f8f8;
          color: #666;
          margin-right: 20rpx;
        }
        
        &.next-btn, &.submit-btn {
          background-color: #09b9a6;
          color: #fff;
        }
        
        &[disabled] {
          opacity: 0.6;
        }
      }
    }
  }

  @media (min-width: 768px) {
    .container {
      max-width: 500px;
      margin: 0 auto;
    }
  }
</style>