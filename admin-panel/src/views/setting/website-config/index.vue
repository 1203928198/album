<template>
  <div class="website-config-container">
    <el-card class="website-config-card">
      <template #header>
        <div class="card-header">
          <span>官网配置</span>
          <el-button type="primary" size="small" @click="handleSave">保存设置</el-button>
        </div>
      </template>

      <el-form :model="configForm" label-width="180px" label-position="left" :rules="rules">
        <el-tabs v-model="activeTab">
          <!-- 基础信息 -->
          <el-tab-pane label="基础信息" name="basic">
            <el-form-item label="官网名称" prop="siteName">
              <el-input v-model="configForm.siteName" placeholder="请输入官网名称" style="width: 350px;" />
            </el-form-item>
            
            <el-form-item label="官网Logo">
              <el-upload
                class="logo-uploader"
                action="#"
                :http-request="uploadLogo"
                :show-file-list="false"
                :before-upload="beforeLogoUpload"
              >
                <img v-if="configForm.logo" :src="configForm.logo" class="logo-image" />
                <el-icon v-else class="logo-uploader-icon"><Plus /></el-icon>
              </el-upload>
              <div class="upload-tip">建议尺寸: 200px x 60px, 格式: PNG, JPG</div>
            </el-form-item>
            
            <el-form-item label="浏览器图标">
              <el-upload
                class="favicon-uploader"
                action="#"
                :http-request="uploadFavicon"
                :show-file-list="false"
                :before-upload="beforeFaviconUpload"
              >
                <img v-if="configForm.favicon" :src="configForm.favicon" class="favicon-image" />
                <el-icon v-else class="favicon-uploader-icon"><Plus /></el-icon>
              </el-upload>
              <div class="upload-tip">建议尺寸: 32px x 32px, 格式: ICO, PNG</div>
            </el-form-item>
            
            <el-form-item label="网站描述" prop="description">
              <el-input
                v-model="configForm.description"
                type="textarea"
                :rows="3"
                placeholder="请输入网站描述，将用于SEO优化"
              />
            </el-form-item>
            
            <el-form-item label="关键字" prop="keywords">
              <el-input
                v-model="configForm.keywords"
                type="textarea"
                :rows="2"
                placeholder="请输入网站关键字，多个关键字用英文逗号分隔"
              />
            </el-form-item>
          </el-tab-pane>
          
          <!-- 底部信息 -->
          <el-tab-pane label="底部信息" name="footer">
            <el-form-item label="版权信息" prop="copyright">
              <el-input v-model="configForm.copyright" placeholder="请输入版权信息，如：© 2023 XXX公司 版权所有" style="width: 350px;" />
            </el-form-item>
            
            <el-form-item label="ICP备案号" prop="icpNumber">
              <el-input v-model="configForm.icpNumber" placeholder="请输入ICP备案号，如：粤ICP备12345678号" style="width: 350px;" />
            </el-form-item>
            
            <el-form-item label="公安备案号" prop="psb">
              <el-input v-model="configForm.psb" placeholder="请输入公安备案号，如：粤公网安备12345678号" style="width: 350px;" />
            </el-form-item>
            
            <el-form-item label="服务条款">
              <el-input
                v-model="configForm.termsOfService"
                type="textarea"
                :rows="4"
                placeholder="请输入服务条款内容，支持HTML格式"
              />
            </el-form-item>
            
            <el-form-item label="隐私政策">
              <el-input
                v-model="configForm.privacyPolicy"
                type="textarea"
                :rows="4"
                placeholder="请输入隐私政策内容，支持HTML格式"
              />
            </el-form-item>
          </el-tab-pane>
          
          <!-- 联系方式 -->
          <el-tab-pane label="联系方式" name="contact">
            <el-form-item label="客服电话" prop="supportPhone">
              <el-input v-model="configForm.supportPhone" placeholder="请输入客服电话" style="width: 350px;" />
            </el-form-item>
            
            <el-form-item label="客服邮箱" prop="supportEmail">
              <el-input v-model="configForm.supportEmail" placeholder="请输入客服邮箱" style="width: 350px;" />
            </el-form-item>
            
            <el-form-item label="联系微信二维码">
              <el-upload
                class="qrcode-uploader"
                action="#"
                :http-request="uploadWechatQrcode"
                :show-file-list="false"
                :before-upload="beforeQrcodeUpload"
              >
                <img v-if="configForm.wechatQrcode" :src="configForm.wechatQrcode" class="qrcode-image" />
                <el-icon v-else class="qrcode-uploader-icon"><Plus /></el-icon>
              </el-upload>
              <div class="upload-tip">建议尺寸: 200px x 200px, 格式: PNG, JPG</div>
            </el-form-item>
            
            <el-form-item label="QQ联系方式" prop="qq">
              <el-input v-model="configForm.qq" placeholder="请输入QQ号码" style="width: 350px;" />
            </el-form-item>
            
            <el-form-item label="公司地址" prop="address">
              <el-input v-model="configForm.address" placeholder="请输入公司地址" style="width: 450px;" />
            </el-form-item>
            
            <el-form-item label="工作时间" prop="workingHours">
              <el-input v-model="configForm.workingHours" placeholder="例如: 周一至周五 9:00-18:00" style="width: 350px;" />
            </el-form-item>
          </el-tab-pane>
          
          <!-- 应用下载 -->
          <el-tab-pane label="应用下载" name="app">
            <el-form-item label="小程序二维码">
              <el-upload
                class="qrcode-uploader"
                action="#"
                :http-request="uploadMiniProgramQrcode"
                :show-file-list="false"
                :before-upload="beforeQrcodeUpload"
              >
                <img v-if="configForm.miniProgramQrcode" :src="configForm.miniProgramQrcode" class="qrcode-image" />
                <el-icon v-else class="qrcode-uploader-icon"><Plus /></el-icon>
              </el-upload>
              <div class="upload-tip">建议尺寸: 200px x 200px, 格式: PNG, JPG</div>
            </el-form-item>
            
            <el-form-item label="iOS应用下载链接" prop="iosAppUrl">
              <el-input v-model="configForm.iosAppUrl" placeholder="请输入iOS应用下载链接或App Store链接" style="width: 450px;" />
            </el-form-item>
            
            <el-form-item label="Android应用下载链接" prop="androidAppUrl">
              <el-input v-model="configForm.androidAppUrl" placeholder="请输入Android应用下载链接" style="width: 450px;" />
            </el-form-item>
            
            <el-form-item label="应用介绍">
              <el-input
                v-model="configForm.appDescription"
                type="textarea"
                :rows="3"
                placeholder="请输入应用介绍，将显示在下载页面"
              />
            </el-form-item>
            
            <el-form-item label="应用截图">
              <el-upload
                class="app-screenshots-uploader"
                action="#"
                :http-request="uploadAppScreenshot"
                list-type="picture-card"
                :file-list="appScreenshotsList"
                :on-remove="handleScreenshotRemove"
                :before-upload="beforeScreenshotUpload"
              >
                <el-icon><Plus /></el-icon>
              </el-upload>
              <div class="upload-tip">建议尺寸: 1080px x 1920px, 格式: PNG, JPG</div>
            </el-form-item>
          </el-tab-pane>
          
          <!-- 社交媒体 -->
          <el-tab-pane label="社交媒体" name="social">
            <el-form-item label="微博地址" prop="weibo">
              <el-input v-model="configForm.social.weibo" placeholder="请输入微博链接" style="width: 450px;" />
            </el-form-item>
            
            <el-form-item label="Twitter地址" prop="twitter">
              <el-input v-model="configForm.social.twitter" placeholder="请输入Twitter链接" style="width: 450px;" />
            </el-form-item>
            
            <el-form-item label="Facebook地址" prop="facebook">
              <el-input v-model="configForm.social.facebook" placeholder="请输入Facebook链接" style="width: 450px;" />
            </el-form-item>
            
            <el-form-item label="LinkedIn地址" prop="linkedin">
              <el-input v-model="configForm.social.linkedin" placeholder="请输入LinkedIn链接" style="width: 450px;" />
            </el-form-item>
            
            <el-form-item label="YouTube地址" prop="youtube">
              <el-input v-model="configForm.social.youtube" placeholder="请输入YouTube链接" style="width: 450px;" />
            </el-form-item>
          </el-tab-pane>
        </el-tabs>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { updateWebsiteConfig } from '@/api'

// 当前活动标签页
const activeTab = ref('basic')

// 应用截图列表
const appScreenshotsList = ref([])

// 配置表单
const configForm = reactive({
  // 基础信息
  siteName: '金融管理系统',
  logo: '',
  favicon: '',
  description: '',
  keywords: '',
  
  // 底部信息
  copyright: '© 2023 金融管理系统 版权所有',
  icpNumber: '',
  psb: '',
  termsOfService: '',
  privacyPolicy: '',
  
  // 联系方式
  supportPhone: '',
  supportEmail: '',
  wechatQrcode: '',
  qq: '',
  address: '',
  workingHours: '周一至周五 9:00-18:00',
  
  // 应用下载
  miniProgramQrcode: '',
  iosAppUrl: '',
  androidAppUrl: '',
  appDescription: '',
  appScreenshots: [],
  
  // 社交媒体
  social: {
    weibo: '',
    twitter: '',
    facebook: '',
    linkedin: '',
    youtube: ''
  }
})

// 表单验证规则
const rules = {
  siteName: [
    { required: true, message: '请输入官网名称', trigger: 'blur' },
    { min: 2, max: 30, message: '长度在 2 到 30 个字符', trigger: 'blur' }
  ],
  description: [
    { max: 300, message: '描述不能超过300个字符', trigger: 'blur' }
  ],
  supportEmail: [
    { type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' }
  ]
}

// 上传Logo前的校验
const beforeLogoUpload = (file) => {
  const isImage = file.type === 'image/jpeg' || file.type === 'image/png'
  const isLt2M = file.size / 1024 / 1024 < 2
  
  if (!isImage) {
    ElMessage.error('Logo只能是JPG或PNG格式!')
  }
  
  if (!isLt2M) {
    ElMessage.error('Logo大小不能超过2MB!')
  }
  
  return isImage && isLt2M
}

// 上传Favicon前的校验
const beforeFaviconUpload = (file) => {
  const isValidType = file.type === 'image/x-icon' || file.type === 'image/png'
  const isLt1M = file.size / 1024 / 1024 < 1
  
  if (!isValidType) {
    ElMessage.error('浏览器图标只能是ICO或PNG格式!')
  }
  
  if (!isLt1M) {
    ElMessage.error('浏览器图标大小不能超过1MB!')
  }
  
  return isValidType && isLt1M
}

// 上传二维码前的校验
const beforeQrcodeUpload = (file) => {
  const isImage = file.type === 'image/jpeg' || file.type === 'image/png'
  const isLt2M = file.size / 1024 / 1024 < 2
  
  if (!isImage) {
    ElMessage.error('二维码只能是JPG或PNG格式!')
  }
  
  if (!isLt2M) {
    ElMessage.error('二维码大小不能超过2MB!')
  }
  
  return isImage && isLt2M
}

// 上传应用截图前的校验
const beforeScreenshotUpload = (file) => {
  const isImage = file.type === 'image/jpeg' || file.type === 'image/png'
  const isLt5M = file.size / 1024 / 1024 < 5
  
  if (!isImage) {
    ElMessage.error('应用截图只能是JPG或PNG格式!')
  }
  
  if (!isLt5M) {
    ElMessage.error('应用截图大小不能超过5MB!')
  }
  
  return isImage && isLt5M
}

// 上传Logo
const uploadLogo = (options) => {
  // 这里应该调用API上传文件，这里只做模拟
  console.log('上传Logo:', options.file.name)
  
  // 模拟上传成功后返回的URL
  const logoUrl = URL.createObjectURL(options.file)
  configForm.logo = logoUrl
  
  ElMessage.success('Logo上传成功')
}

// 上传Favicon
const uploadFavicon = (options) => {
  console.log('上传Favicon:', options.file.name)
  
  const faviconUrl = URL.createObjectURL(options.file)
  configForm.favicon = faviconUrl
  
  ElMessage.success('浏览器图标上传成功')
}

// 上传微信二维码
const uploadWechatQrcode = (options) => {
  console.log('上传微信二维码:', options.file.name)
  
  const qrcodeUrl = URL.createObjectURL(options.file)
  configForm.wechatQrcode = qrcodeUrl
  
  ElMessage.success('微信二维码上传成功')
}

// 上传小程序二维码
const uploadMiniProgramQrcode = (options) => {
  console.log('上传小程序二维码:', options.file.name)
  
  const qrcodeUrl = URL.createObjectURL(options.file)
  configForm.miniProgramQrcode = qrcodeUrl
  
  ElMessage.success('小程序二维码上传成功')
}

// 上传应用截图
const uploadAppScreenshot = (options) => {
  console.log('上传应用截图:', options.file.name)
  
  const screenshotUrl = URL.createObjectURL(options.file)
  
  // 添加到截图列表
  appScreenshotsList.value.push({
    name: options.file.name,
    url: screenshotUrl
  })
  
  // 添加到配置中
  configForm.appScreenshots.push(screenshotUrl)
  
  ElMessage.success('应用截图上传成功')
}

// 删除应用截图
const handleScreenshotRemove = (file) => {
  // 从截图列表中删除
  const index = appScreenshotsList.value.findIndex(item => item.url === file.url)
  if (index !== -1) {
    appScreenshotsList.value.splice(index, 1)
  }
  
  // 从配置中删除
  const configIndex = configForm.appScreenshots.findIndex(url => url === file.url)
  if (configIndex !== -1) {
    configForm.appScreenshots.splice(configIndex, 1)
  }
}

// 保存设置
const handleSave = () => {
  // 调用API保存设置
  updateWebsiteConfig(configForm).then(() => {
    ElMessage.success('官网配置已保存')
  }).catch(error => {
    ElMessage.error('保存失败: ' + error.message)
  })
}
</script>

<style lang="scss" scoped>
.website-config-container {
  padding: 20px;
  
  .website-config-card {
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
    
    .logo-uploader,
    .favicon-uploader,
    .qrcode-uploader {
      border: 1px dashed #d9d9d9;
      border-radius: 6px;
      cursor: pointer;
      position: relative;
      overflow: hidden;
      transition: border-color 0.3s;
      
      &:hover {
        border-color: #409EFF;
      }
      
      .logo-uploader-icon,
      .favicon-uploader-icon,
      .qrcode-uploader-icon {
        font-size: 28px;
        color: #8c939d;
        width: 178px;
        height: 60px;
        line-height: 60px;
        text-align: center;
      }
      
      .logo-image {
        width: 178px;
        height: 60px;
        display: block;
      }
      
      .favicon-image {
        width: 32px;
        height: 32px;
        display: block;
        margin: 10px;
      }
      
      .qrcode-image {
        width: 150px;
        height: 150px;
        display: block;
      }
    }
    
    .favicon-uploader {
      .favicon-uploader-icon {
        width: 50px;
        height: 50px;
        line-height: 50px;
      }
    }
    
    .qrcode-uploader {
      .qrcode-uploader-icon {
        width: 150px;
        height: 150px;
        line-height: 150px;
      }
    }
    
    .upload-tip {
      font-size: 12px;
      color: #606266;
      margin-top: 5px;
    }
    
    :deep(.el-tabs__nav) {
      margin-bottom: 20px;
    }
  }
}
</style> 