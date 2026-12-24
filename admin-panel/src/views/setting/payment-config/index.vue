<template>
  <div class="payment-config-container">
    <el-card class="payment-config-card">
      <template #header>
        <div class="card-header">
          <span>平台收款配置</span>
          <div>
            <el-button @click="refreshList" style="margin-left: 10px;">刷新</el-button>
            <el-button type="primary" @click="handleSave">保存设置</el-button>
          </div>
        </div>
      </template>

      <el-form :model="configForm" label-width="180px" label-position="left" autocomplete="off">
        <!-- 隐藏字段防止浏览器自动填充 -->
        <input type="text" style="display:none" />
        <input type="password" style="display:none" />
        <el-tabs v-model="activeTab">
          <!-- 基础设置（已隐藏） -->
          <!--          <el-tab-pane label="基础设置" name="basic">
            <el-alert
              title="平台收款配置用于用户端购买会员、购买代理商套餐等场景，与商家收款配置相互独立"
              type="info"
              :closable="false"
              class="config-alert"
              style="margin-bottom: 20px;"
            />

            <el-form-item label="默认支付方式">
              <el-select v-model="configForm.defaultPayment" placeholder="请选择默认支付方式" style="width: 300px;" @change="() => saveSettings(['base_setting_default_method'])">
                <el-option label="微信支付" value="0" />
              </el-select>
            </el-form-item>

            <el-form-item label="支付超时时间">
              <el-input-number v-model="configForm.paymentTimeout" :min="1" :max="1440" controls-position="right" style="width: 300px;" @change="() => saveSettings(['base_setting_pay_timeout'])" />
              <span class="unit">分钟</span>
            </el-form-item>

            <el-form-item label="会员购买折扣">
              <el-input-number v-model="configForm.membershipDiscount" :min="0" :max="1" :precision="2" :step="0.01" controls-position="right" style="width: 300px;"
                               @change="() => saveSettings(['base_setting_discount'])"/>
              <span class="unit">小数表示，如0.95代表95折</span>
            </el-form-item>

            <el-form-item label="代理商购买折扣">
              <el-input-number v-model="configForm.agentDiscount" :min="0" :max="1" :precision="2" :step="0.01" controls-position="right" style="width: 300px;"
                               @change="() => saveSettings(['base_setting_dls_discount'])"/>
              <span class="unit">小数表示，如0.9代表9折</span>
            </el-form-item>

            <el-form-item label="订单自动关闭">
              <el-switch v-model="configForm.autoCloseOrder"
                         :active-value="1"
                         :inactive-value="0"
                         @change="saveSettings(['base_setting_order_on'])"
              />
              <span class="description" v-if="configForm.autoCloseOrder">
                超过支付超时时间后自动关闭未支付订单
              </span>
            </el-form-item>
          </el-tab-pane>-->

          <!-- 微信支付配置 -->
          <el-tab-pane label="微信支付配置" name="wechat">
            <el-form-item label="系统基础域名">
              <el-input v-model="configForm.baseDomain" placeholder="请输入域名，如 https://123.wwyxc.cn" style="width: 300px;"
                autocomplete="off" />
              <div style="color: #e6a23c; font-size: 12px; margin-top: 4px;">
                全局配置：支付回调、文件访问、API地址等均基于此域名拼接，修改后全局生效
              </div>
            </el-form-item>

            <el-form-item label="商户号">
              <el-input v-model="configForm.wechat.mchId" placeholder="请输入微信支付商户号" style="width: 300px;"
                autocomplete="off" />
            </el-form-item>

            <!--            <el-form-item label="APPID">
              <el-input v-model="configForm.wechat.appId" placeholder="请输入微信应用ID" style="width: 300px;"
                        @change="() => saveSettings(['wechat_pay_config_appid'])"/>
            </el-form-item>-->

            <el-form-item label="API密钥">
              <el-input v-model="configForm.wechat.apiKey" type="password" show-password placeholder="请输入API密钥"
                style="width: 300px;" autocomplete="new-password" />
            </el-form-item>

            <!--            <el-form-item label="回调地址">
              <el-input v-model="configForm.wechat.notifyUrl" placeholder="请输入支付回调地址" style="width: 300px;"
                        @change="() => saveSettings(['platform_pay_notify_url'])"/>
            </el-form-item>-->

            <!--            <el-form-item label="API证书">
              <el-upload
                action="#"
                :http-request="uploadCertFile"
                :limit="1"
                :file-list="certFileList"
              >
                <el-button type="primary">上传证书文件</el-button>
                <template #tip>
                  <div class="el-upload__tip">请上传微信支付API证书(.p12文件)</div>
                </template>
              </el-upload>
            </el-form-item>-->

            <el-form-item label="接口模式">
              <el-radio-group v-model="configForm.wechat.mode">
                <el-radio label="0">普通模式</el-radio>
                <el-radio label="1">沙箱模式</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-tab-pane>

          <!-- 支付图标配置 -->
          <el-tab-pane label="支付图标配置" name="payIcon">
            <el-alert title="上传的支付图标会在「店铺 / 动态 / 我的」页面，根据用户支付开通状态展示。留空则使用默认图标。" type="info" :closable="false"
              style="margin-bottom: 20px;" />

            <el-form-item label="支付图标">
              <div style="display: flex; align-items: flex-start; gap: 16px;">
                <el-upload class="pay-icon-uploader" :show-file-list="false" :before-upload="beforeAvatarUpload"
                  :http-request="customUpload">
                  <img v-if="payIconUrl" :src="payIconUrl" class="pay-icon-preview" @error="onPreviewError" />
                  <el-icon v-else class="avatar-uploader-icon"><Plus /></el-icon>
                </el-upload>
                <div>
                  <div style="color: #909399; font-size: 12px; margin-top: 8px;">
                    建议上传横向小图标（宽高比约 9:5），点击图片可重新上传
                  </div>
                  <el-button v-if="payIconUrl" text type="danger" @click="clearPayIcon" style="margin-top: 8px; padding: 0;">
                    清除图标（恢复默认）
                  </el-button>
                </div>
              </div>
            </el-form-item>
          </el-tab-pane>

          <!-- 微信转账配置（V3） -->
          <el-tab-pane label="微信转账配置" name="wechatTransfer">
            <el-alert title="微信转账配置用于佣金提现、商家转账到零钱等场景，使用微信支付V3接口" type="info" :closable="false"
              style="margin-bottom: 20px;" />

            <!--            <el-form-item label="转账API版本">
              <el-radio-group v-model="configForm.wechatTransfer.transferVersion"
                              @change="() => saveSettings(['wechat_pay_transfer_version'])">
                <el-radio label="V2">V2（企业付款到零钱·旧版）</el-radio>
                <el-radio label="V3">V3（商家转账·新版）</el-radio>
              </el-radio-group>
            </el-form-item>-->

            <el-form-item label="商户私钥">
              <div style="display: flex; align-items: flex-start; gap: 10px;">
                <el-input v-model="configForm.wechatTransfer.privateKey" type="textarea" :rows="4"
                  placeholder="上传 apiclient_key.pem 或手动粘贴" style="width: 500px;" autocomplete="off" />
                <el-upload action="#" :auto-upload="false" :show-file-list="false" accept=".pem"
                  @change="handlePrivateKeyUpload">
                  <el-button type="primary">上传 .pem</el-button>
                </el-upload>
              </div>
              <div style="color: #909399; font-size: 12px; margin-top: 4px;">上传 apiclient_key.pem 文件，自动读取私钥内容</div>
            </el-form-item>

            <el-form-item label="证书序列号">
              <div style="display: flex; align-items: center; gap: 10px;">
                <el-input v-model="configForm.wechatTransfer.certSerialNo" placeholder="上传 apiclient_cert.pem 自动解析"
                  style="width: 500px;" autocomplete="off" />
                <el-upload action="#" :auto-upload="false" :show-file-list="false" accept=".pem"
                  @change="handleCertUpload">
                  <el-button type="primary">上传 .pem</el-button>
                </el-upload>
              </div>
              <div style="color: #909399; font-size: 12px; margin-top: 4px;">上传 apiclient_cert.pem 文件，自动提取证书序列号</div>
            </el-form-item>

            <el-form-item label="APIv3密钥">
              <el-input v-model="configForm.wechatTransfer.apiv3Key" type="password" show-password
                placeholder="请输入APIv3密钥" style="width: 500px;" autocomplete="new-password" />
              <div style="color: #909399; font-size: 12px; margin-top: 4px;">用于回调通知解密，在微信商户平台设置</div>
            </el-form-item>
          </el-tab-pane>
          <el-tab-pane label="虚拟支付配置" name="wechatVirtualPay">
            <el-alert title="微信小程序虚拟支付配置用于微信小程序环境下会员、代理商、卡密、存储空间等虚拟道具购买场景" type="info" :closable="false"
              style="margin-bottom: 20px;" />
            <el-form-item label="OfferId">
              <el-input v-model="configForm.wechatVirtualPay.offerId" placeholder="" style="width: 300px;"
                autocomplete="off" />
              <div style="color: #e6a23c; font-size: 12px; margin-top: 4px;">
                从微信小程序后台虚拟支付配置获取
              </div>
            </el-form-item>


            <el-form-item label="沙箱环境AppKey">
              <el-input v-model="configForm.wechatVirtualPay.sandboxAppKey" type="password" show-password
                placeholder="请输入沙箱环境AppKey" style="width: 300px;" autocomplete="new-password" />
            </el-form-item>
            <el-form-item label="普通环境AppKey">
              <el-input v-model="configForm.wechatVirtualPay.prodAppKey" type="password" show-password
                placeholder="请输入普通环境AppKey" style="width: 300px;" autocomplete="new-password" />
            </el-form-item>

            <el-form-item label="环境">
              <el-radio-group v-model="configForm.wechatVirtualPay.virtualPayEnv">
                <el-radio label="0">普通环境</el-radio>
                <el-radio label="1">沙箱环境</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-tab-pane>

          <!-- 银联支付配置 -->
          <!--          <el-tab-pane label="银联支付配置" name="unionpay">
            <el-form-item label="商户号">
              <el-input v-model="configForm.unionpay.mchId" placeholder="请输入银联商户号" style="width: 300px;" />
            </el-form-item>

            <el-form-item label="安全密钥">
              <el-input v-model="configForm.unionpay.securityKey" type="password" show-password placeholder="请输入安全密钥" style="width: 300px;" />
            </el-form-item>

            <el-form-item label="接口模式">
              <el-radio-group v-model="configForm.unionpay.mode">
                <el-radio label="normal">普通模式</el-radio>
                <el-radio label="sandbox">沙箱模式</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-tab-pane>-->

          <!-- 优惠活动 -->
          <!--          <el-tab-pane label="优惠活动" name="promotion">
            <el-form-item label="首次购买折扣">
              <el-switch v-model="configForm.firstPurchaseDiscount"
                         :active-value="1"
                         :inactive-value="0"
                         @change="saveSettings(['promotion_first_status'])"
              />
              <template v-if="configForm.firstPurchaseDiscount === 1">
                <el-input-number
                  v-model="configForm.firstPurchaseDiscountValue"
                  :min="0"
                  :max="1"
                  :precision="2"
                  :step="0.01"
                  style="width: 120px; margin-left: 15px;"
                  @change="() => saveSettings(['promotion_first_discount'])"
                />
                <span class="unit">小数表示，如0.8代表8折</span>
              </template>
            </el-form-item>

            <el-form-item label="限时折扣">
              <el-switch v-model="configForm.timeDiscount"
                         :active-value="1"
                         :inactive-value="0"
                         @change="saveSettings(['promotion_limit_discount'])"
              />
              <template v-if="configForm.timeDiscount === 1">
                <div class="sub-form-item">
                  <span class="sub-label">折扣力度:</span>
                  <el-input-number
                    v-model="configForm.timeDiscountValue"
                    :min="0"
                    :max="1"
                    :precision="2"
                    :step="0.01"
                    style="width: 120px;"
                    @change="() => saveSettings(['promotion_discount_intensity'])"
                  />
                  <span class="unit">小数表示，如0.8代表8折</span>
                </div>
                <div class="sub-form-item">
                  <span class="sub-label">开始时间:</span>
                  <el-date-picker
                    v-model="configForm.timeDiscountStartTime"
                    type="datetime"
                    placeholder="选择开始时间"
                    style="width: 220px;"
                    @change="handleStartTimeChange"
                  />
                </div>
                <div class="sub-form-item">
                  <span class="sub-label">结束时间:</span>
                  <el-date-picker
                    v-model="configForm.timeDiscountEndTime"
                    type="datetime"
                    placeholder="选择结束时间"
                    style="width: 220px;"
                    @change="handleEndTimeChange"
                  />
                </div>
              </template>
            </el-form-item>

            <el-form-item label="推荐奖励">
              <el-switch v-model="configForm.referralReward"
                         :active-value="1"
                         :inactive-value="0"
                         @change="saveSettings(['promotion_bonus'])"
              />
              <template v-if="configForm.referralReward  === 1">
                <div class="sub-form-item">
                  <span class="sub-label">推荐人奖励:</span>
                  <el-input-number
                    v-model="configForm.referralRewardReferrerAmount"
                    :min="0"
                    :step="1"
                    controls-position="right"        style="width: 120px;"
                    @change="() => saveSettings(['promotion_person_bonus'])"
                  />
                  <span class="unit">元</span>
                </div>
                <div class="sub-form-item">
                  <span class="sub-label">被推荐人折扣:</span>
                  <el-input-number
                    v-model="configForm.referralRewardRefereeDiscount"
                    :min="0"
                    :max="1"
                    :precision="2"
                    :step="0.01"
                    style="width: 120px;"
                    @change="() => saveSettings(['promotion_discount'])"
                  />
                  <span class="unit">小数表示，如0.9代表9折</span>
                </div>
              </template>
            </el-form-item>
          </el-tab-pane>-->
        </el-tabs>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { uploadedImageUrl } from '@/utils/uploadResult'
import { addSystemConfig, getSystemConfig, getSystemConfigByKey, updatePaymentConfig, upLoadImg } from '@/api'

// 当前活动标签页
const activeTab = ref('wechat')

// 支付图标配置（管理端动态配置，key 存 system_config）
const PAY_ICON_KEY = 'pay_icon_url'
const payIconUrl = ref('')

// 证书文件列表
const certFileList = ref([])

// 配置表单 - 修正数据结构以匹配模板使用
const configForm = reactive({
  // 基础设置
  baseDomain: '',
  defaultPayment: '',
  paymentTimeout: 0,
  enabledPayments: ['0'],
  membershipDiscount: 0.00,
  agentDiscount: 0.00,
  autoCloseOrder: 0,

  // 微信支付配置
  wechat: {
    mchId: '',
    appId: '',
    apiKey: '',
    certPath: '',
    mode: '0',
    notifyUrl: '/api/platform-pay/notify/wechat'
  },
  // 微信虚拟支付配置
  wechatVirtualPay: {
    virtualPayEnv: '0',
    offerId: '',
    sandboxAppKey: '',
    prodAppKey: ''
  },

  // 微信转账配置（V3）
  wechatTransfer: {
    privateKey: '',
    certSerialNo: '',
    transferVersion: 'V3',
    apiv3Key: ''
  },

  // 优惠活动 - 保持与模板一致的数据结构
  firstPurchaseDiscount: 0,
  timeDiscount: 0,
  referralReward: 0,

  // 优惠活动详细配置（独立字段）
  firstPurchaseDiscountValue: 0,
  timeDiscountValue: 0.,
  timeDiscountStartTime: '',
  timeDiscountEndTime: '',
  referralRewardReferrerAmount: 0,
  referralRewardRefereeDiscount: 0
})
// 处理开始时间变化
const handleStartTimeChange = (value) => {
  // 保存设置
  saveSettings(['promotion_discount_start_time']);
  // 验证时间范围
  validateTimeDiscount();
}

// 处理结束时间变化
const handleEndTimeChange = (value) => {
  // 保存设置
  saveSettings(['promotion_discount_end_time']);
  // 验证时间范围
  validateTimeDiscount();
}

// 查询列表 - 修正后的数据加载逻辑
const fetchRebateList = () => {
  getSystemConfig(5).then(res => {
    console.log('查询列表:', res);
    if (res.data && res.data.code === 200) {
      if (res.data.data) {
        console.log('查询列表:', res.data.data);
        // 根据 configKey 分别赋值到对应的字段
        res.data.data.forEach(item => {
          switch (item.configKey) {
            case 'base_setting_default_method':
              configForm.defaultPayment = item.configValue || '0';
              break;
            case 'base_setting_pay_timeout':
              configForm.paymentTimeout = parseInt(item.configValue) || 30;
              break;
            /*case 'base_setting_pay_method':
              try {
                configForm.enabledPayments = JSON.parse(item.configValue) || ['alipay', 'wechat', 'unionpay'];
              } catch (e) {
                configForm.enabledPayments = item.configValue ? item.configValue.split(',') : ['alipay', 'wechat', 'unionpay'];
              }
              break;*/
            case 'base_setting_discount':
              configForm.membershipDiscount = parseFloat(item.configValue) || 0;
              break;
            case 'base_setting_dls_discount':
              configForm.agentDiscount = parseFloat(item.configValue) || 0;
              break;
            case 'base_setting_order_on':
              configForm.autoCloseOrder = parseInt(item.configValue) || 0;
              break;
            case 'wechat_pay_config_code':
              configForm.wechat.mchId = item.configValue || '';
              break;
            case 'wechat_pay_config_appid':
              configForm.wechat.appId = item.configValue || '';
              break;
            case 'wechat_pay_config_api_key':
              configForm.wechat.apiKey = item.configValue || '';
              break;
            case 'wechat_pay_config_api_ssl':
              configForm.wechat.certPath = item.configValue || '';
              break;
            case 'wechat_pay_config_interface_mode':
              configForm.wechat.mode = item.configValue || '0';
              break;
            case 'platform_pay_notify_url':
              configForm.wechat.notifyUrl = item.configValue || '/api/platform-pay/notify/wechat';
              break;
            case 'wechat_pay_config_private_key':
              configForm.wechatTransfer.privateKey = item.configValue || '';
              break;
            case 'wechat_pay_config_cert_serial_no':
              configForm.wechatTransfer.certSerialNo = item.configValue || '';
              break;
            case 'wechat_pay_transfer_version':
              configForm.wechatTransfer.transferVersion = item.configValue || 'V3';
              break;
            case 'wechat_pay_config_apiv3_key':
              configForm.wechatTransfer.apiv3Key = item.configValue || '';
              break;
            case 'promotion_first_status':
              configForm.firstPurchaseDiscount = parseInt(item.configValue) || 0;
              break;
            case 'promotion_first_discount':
              configForm.firstPurchaseDiscountValue = parseFloat(item.configValue) || 0;
              break;
            case 'promotion_limit_discount':
              configForm.timeDiscount = parseInt(item.configValue) || 0;
              break;
            case 'promotion_discount_intensity':
              configForm.timeDiscountValue = parseFloat(item.configValue) || 0;
              break;
            case 'promotion_discount_start_time':
              configForm.timeDiscountStartTime = item.configValue;
              break;
            case 'promotion_discount_end_time':
              configForm.timeDiscountEndTime = item.configValue;
              break;
            case 'promotion_bonus':
              configForm.referralReward = parseInt(item.configValue) || 0;
              break;
            case 'promotion_person_bonus':
              configForm.referralRewardReferrerAmount = parseFloat(item.configValue) || 0;
              break;
            case 'promotion_discount':
              configForm.referralRewardRefereeDiscount = parseFloat(item.configValue) || 0;
              break;
            case 'wechat_virtual_pay_env':
              configForm.wechatVirtualPay.virtualPayEnv = item.configValue || '0';
              break;
            case 'wechat_virtual_pay_offer_id':
              configForm.wechatVirtualPay.offerId = item.configValue || '';
              break;
            case 'wechat_virtual_pay_sandbox_app_key':
              configForm.wechatVirtualPay.sandboxAppKey = item.configValue || '';
              break;
            case 'wechat_virtual_pay_prod_app_key':
              configForm.wechatVirtualPay.prodAppKey = item.configValue || '';
              break;
            case PAY_ICON_KEY:
              payIconUrl.value = item.configValue || '';
              break;
          }
        });
        console.log('详情数据:', configForm);
      }
    }
  }).catch(error => {
    console.error('获取支付配置失败:', error);
    ElMessage.error('获取支付配置失败');
  })
}




//刷新方法
const refreshList = () => {
  fetchRebateList()
}
onMounted(() => {
  fetchRebateList()
  fetchBaseDomain()
})

// 获取系统基础域名
const fetchBaseDomain = () => {
  getSystemConfigByKey('base_domain').then(res => {
    if (res.data && res.data.code === 200 && res.data.data) {
      configForm.baseDomain = res.data.data
    }
  }).catch(error => {
    console.error('获取系统基础域名失败:', error)
  })
}

// 保存系统基础域名
const saveBaseDomain = () => {
  const saveData = [{ configKey: 'base_domain', configValue: configForm.baseDomain }]
  addSystemConfig(saveData).then(res => {
    if (res.data && res.data.code === 200) {
      ElMessage.success('系统基础域名保存成功')
    }
  }).catch(error => {
    ElMessage.error('系统基础域名保存失败: ' + error.message)
  })
}

// 上传证书文件
const uploadCertFile = (options) => {
  // 这里应该调用API上传文件，这里只做模拟
  console.log('上传文件:', options.file.name)

  // 更新文件列表
  certFileList.value = [{
    name: options.file.name,
    url: ''
  }]

  // 更新配置
  configForm.wechat.certPath = options.file.name

  ElMessage.success('证书文件上传成功')
}

// 上传 apiclient_key.pem，读取私钥内容
const handlePrivateKeyUpload = (uploadFile) => {
  const file = uploadFile.raw || uploadFile
  if (!file) return
  const reader = new FileReader()
  reader.onload = (e) => {
    const content = e.target.result.trim()
    if (!content.includes('-----BEGIN PRIVATE KEY-----')) {
      ElMessage.error('文件内容不是有效的私钥PEM格式')
      return
    }
    configForm.wechatTransfer.privateKey = content
    ElMessage.success('私钥文件读取成功')
  }
  reader.onerror = () => {
    ElMessage.error('文件读取失败')
  }
  reader.readAsText(file)
}

// 支付图标上传前校验
const beforeAvatarUpload = (file) => {
  const isLt2M = file.size / 1024 / 1024 < 2
  if (!isLt2M) {
    ElMessage.error('图片大小不能超过 2MB')
  }
  return isLt2M
}

// 支付图标上传
const customUpload = async (options) => {
  const formData = new FormData()
  formData.append('file', options.file)
  formData.append('path', 'pay/icon')
  try {
    const response = await upLoadImg(formData)
    const body = response?.data
    if (body && body.code === 200 && body.success !== false) {
      payIconUrl.value = uploadedImageUrl(response)
      ElMessage.success('上传成功，点击「保存设置」生效')
      options.onSuccess?.(body)
      return response
    }
    const errorMessage = body?.message || '上传失败'
    throw new Error(errorMessage)
  } catch (error) {
    console.error('支付图标上传失败:', error)
    options.onError?.(error)
    ElMessage.error(error.message || '上传失败，请检查网络或图片权限')
    return Promise.reject(error)
  }
}

// 清除支付图标（恢复默认）
const clearPayIcon = () => {
  payIconUrl.value = ''
  ElMessage.info('已清除，点击「保存设置」后端上恢复默认图标')
}

const onPreviewError = () => {}

// 上传 apiclient_cert.pem，解析证书序列号
const handleCertUpload = (uploadFile) => {
  const file = uploadFile.raw || uploadFile
  if (!file) return
  const reader = new FileReader()
  reader.onload = (e) => {
    const content = e.target.result.trim()
    if (!content.includes('-----BEGIN CERTIFICATE-----')) {
      ElMessage.error('文件内容不是有效的证书PEM格式')
      return
    }
    try {
      // 提取 Base64 编码的证书体
      const b64 = content
        .replace('-----BEGIN CERTIFICATE-----', '')
        .replace('-----END CERTIFICATE-----', '')
        .replace(/\s+/g, '')
      const binary = atob(b64)
      const bytes = new Uint8Array(binary.length)
      for (let i = 0; i < binary.length; i++) {
        bytes[i] = binary.charCodeAt(i)
      }
      // 解析 DER 结构，提取序列号
      const serialHex = extractSerialFromDER(bytes)
      if (serialHex) {
        configForm.wechatTransfer.certSerialNo = serialHex.toUpperCase()
        ElMessage.success('证书序列号解析成功: ' + serialHex.toUpperCase())
      } else {
        ElMessage.error('无法从证书中提取序列号')
      }
    } catch (err) {
      console.error('证书解析失败:', err)
      ElMessage.error('证书解析失败: ' + err.message)
    }
  }
  reader.onerror = () => {
    ElMessage.error('文件读取失败')
  }
  reader.readAsText(file)
}

// 从 DER 编码的 X.509 证书中提取序列号
// 结构: SEQUENCE { tbsCertificate SEQUENCE { version [0] EXPLICIT, serialNumber INTEGER, ... } }
const extractSerialFromDER = (bytes) => {
  let offset = 0
  // 外层 SEQUENCE
  if (bytes[offset] !== 0x30) return null
  offset++
  offset = skipLength(bytes, offset)
  // tbsCertificate SEQUENCE
  if (bytes[offset] !== 0x30) return null
  offset++
  offset = skipLength(bytes, offset)
  // version [0] EXPLICIT (可选，v3 证书有此字段)
  if (bytes[offset] === 0xA0) {
    offset++
    const vLen = readLength(bytes, offset)
    offset = vLen.nextOffset + vLen.length
  }
  // serialNumber INTEGER
  if (bytes[offset] !== 0x02) return null
  offset++
  const sLen = readLength(bytes, offset)
  offset = sLen.nextOffset
  let hex = ''
  for (let i = 0; i < sLen.length; i++) {
    // 跳过前导 0x00（符号位填充）
    if (i === 0 && bytes[offset + i] === 0x00 && sLen.length > 1) continue
    hex += bytes[offset + i].toString(16).padStart(2, '0')
  }
  return hex
}

const readLength = (bytes, offset) => {
  if (bytes[offset] < 0x80) {
    return { length: bytes[offset], nextOffset: offset + 1 }
  }
  const numBytes = bytes[offset] & 0x7F
  let length = 0
  for (let i = 0; i < numBytes; i++) {
    length = (length << 8) | bytes[offset + 1 + i]
  }
  return { length, nextOffset: offset + 1 + numBytes }
}

const skipLength = (bytes, offset) => {
  const result = readLength(bytes, offset)
  return result.nextOffset
}

// 验证限时折扣时间范围
const validateTimeDiscount = () => {
  if (configForm.timeDiscount === 1) {
    const startTime = new Date(configForm.timeDiscountStartTime);
    const endTime = new Date(configForm.timeDiscountEndTime);

    if (configForm.timeDiscountStartTime && configForm.timeDiscountEndTime && startTime > endTime) {
      ElMessage.error('开始时间不能大于结束时间');
      return false;
    }
  }
  return true;
}

// 保存设置
const handleSave = () => {
  // 保存基础域名
  saveBaseDomain()
  // 保存所有支付相关配置
  saveSettings()
}
// 保存设置 - 参考commission页面的实现方式
const saveSettings = (specificKeys = null) => {
  // 如果是保存限时折扣相关设置，先验证时间范围
  if (specificKeys && specificKeys.some(key =>
    key.includes('promotion_discount'))) {
    if (!validateTimeDiscount()) {
      return;
    }
  }
  let saveData;

  if (specificKeys && Array.isArray(specificKeys) && specificKeys.length > 0) {    // 只保存指定的配置项
    saveData = specificKeys.map(key => {
      const configMap = {
        'base_setting_default_method': configForm.defaultPayment,
        'base_setting_pay_timeout': configForm.paymentTimeout,
        'base_setting_pay_method': JSON.stringify(configForm.enabledPayments),
        'base_setting_discount': configForm.membershipDiscount,
        'base_setting_dls_discount': configForm.agentDiscount,
        'base_setting_order_on': configForm.autoCloseOrder,
        'wechat_pay_config_code': configForm.wechat.mchId,
        'wechat_pay_config_appid': configForm.wechat.appId,
        'wechat_pay_config_api_key': configForm.wechat.apiKey,
        'wechat_pay_config_api_ssl': configForm.wechat.certPath,
        'wechat_pay_config_interface_mode': configForm.wechat.mode,
        'platform_pay_notify_url': configForm.wechat.notifyUrl,
        'wechat_virtual_pay_env': configForm.wechatVirtualPay.virtualPayEnv,
        'wechat_virtual_pay_offer_id': configForm.wechatVirtualPay.offerId,
        'wechat_virtual_pay_sandbox_app_key': configForm.wechatVirtualPay.sandboxAppKey,
        'wechat_virtual_pay_prod_app_key': configForm.wechatVirtualPay.prodAppKey,
        'wechat_pay_config_private_key': configForm.wechatTransfer.privateKey,
        'wechat_pay_config_cert_serial_no': configForm.wechatTransfer.certSerialNo,
        'wechat_pay_transfer_version': configForm.wechatTransfer.transferVersion,
        'wechat_pay_config_apiv3_key': configForm.wechatTransfer.apiv3Key,
        'promotion_first_status': configForm.firstPurchaseDiscount ? 1 : 0,
        'promotion_first_discount': configForm.firstPurchaseDiscountValue,
        'promotion_limit_discount': configForm.timeDiscount ? 1 : 0,
        'promotion_discount_intensity': configForm.timeDiscountValue,
        'promotion_discount_start_time': configForm.timeDiscountStartTime,
        'promotion_discount_end_time': configForm.timeDiscountEndTime,
        'promotion_bonus': configForm.referralReward ? 1 : 0,
        'promotion_person_bonus': configForm.referralRewardReferrerAmount,
        'promotion_discount': configForm.referralRewardRefereeDiscount,
        [PAY_ICON_KEY]: payIconUrl.value
      };
      return {
        configKey: key,
        configValue: configMap[key]
      };
    });
  } else {
    // 保存所有配置项前也要验证时间范围
    if (!validateTimeDiscount()) {
      return;
    }
    // 保存所有配置项（默认行为）
    saveData = [
      { configKey: 'base_setting_default_method', configValue: configForm.defaultPayment },
      { configKey: 'base_setting_pay_timeout', configValue: configForm.paymentTimeout },
      { configKey: 'base_setting_pay_method', configValue: JSON.stringify(configForm.enabledPayments) },
      { configKey: 'base_setting_discount', configValue: configForm.membershipDiscount },
      { configKey: 'base_setting_dls_discount', configValue: configForm.agentDiscount },
      { configKey: 'base_setting_order_on', configValue: configForm.autoCloseOrder },
      { configKey: 'wechat_pay_config_code', configValue: configForm.wechat.mchId },
      { configKey: 'wechat_pay_config_appid', configValue: configForm.wechat.appId },
      { configKey: 'wechat_pay_config_api_key', configValue: configForm.wechat.apiKey },
      { configKey: 'wechat_pay_config_api_ssl', configValue: configForm.wechat.certPath },
      { configKey: 'wechat_pay_config_interface_mode', configValue: configForm.wechat.mode },
      { configKey: 'platform_pay_notify_url', configValue: configForm.wechat.notifyUrl },
      { configKey: 'wechat_pay_config_private_key', configValue: configForm.wechatTransfer.privateKey },
      { configKey: 'wechat_pay_config_cert_serial_no', configValue: configForm.wechatTransfer.certSerialNo },
      { configKey: 'wechat_pay_transfer_version', configValue: configForm.wechatTransfer.transferVersion },
      { configKey: 'wechat_pay_config_apiv3_key', configValue: configForm.wechatTransfer.apiv3Key },
      { configKey: 'promotion_first_status', configValue: configForm.firstPurchaseDiscount ? 1 : 0 },
      { configKey: 'promotion_first_discount', configValue: configForm.firstPurchaseDiscountValue },
      { configKey: 'promotion_limit_discount', configValue: configForm.timeDiscount ? 1 : 0 },
      { configKey: 'promotion_discount_intensity', configValue: configForm.timeDiscountValue },
      { configKey: 'promotion_discount_start_time', configValue: configForm.timeDiscountStartTime },
      { configKey: 'promotion_discount_end_time', configValue: configForm.timeDiscountEndTime },
      { configKey: 'promotion_bonus', configValue: configForm.referralReward ? 1 : 0 },
      { configKey: 'promotion_person_bonus', configValue: configForm.referralRewardReferrerAmount },
      { configKey: 'promotion_discount', configValue: configForm.referralRewardRefereeDiscount },
      { configKey: PAY_ICON_KEY, configValue: payIconUrl.value }
    ];
  }

  console.log('保存数据:', saveData);

  // 调用后端API保存数据
  addSystemConfig(saveData).then(res => {
    if (res.data && res.data.code === 200) {
      ElMessage.success('设置保存成功');
    }
  }).catch(error => {
    ElMessage.error('设置保存失败: ' + error.message);
  });
}

</script>

<style lang="scss" scoped>
.payment-config-container {
  padding: 20px;

  .payment-config-card {
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }

    .config-alert {
      margin-bottom: 20px;
    }

    .unit {
      margin-left: 10px;
      color: #606266;
    }

    .description {
      margin-left: 10px;
      color: #909399;
      font-size: 14px;
    }

    .sub-form-item {
      margin: 10px 0 10px 30px;
      display: flex;
      align-items: center;

      .sub-label {
        width: 100px;
        text-align: right;
        margin-right: 12px;
        color: #606266;
      }
    }
  }

  :deep(.el-tabs__nav) {
    margin-bottom: 20px;
  }

  .pay-icon-uploader {
    :deep(.el-upload) {
      border: 1px dashed #d9d9d9;
      border-radius: 8px;
      cursor: pointer;
      position: relative;
      overflow: hidden;
      transition: border-color 0.2s;

      &:hover {
        border-color: #409eff;
      }
    }

    .pay-icon-preview {
      display: block;
      width: 180px;
      height: 80px;
      object-fit: contain;
      background: #f5f7fa;
    }

    .avatar-uploader-icon {
      display: flex;
      justify-content: center;
      align-items: center;
      width: 180px;
      height: 80px;
      font-size: 28px;
      color: #8c939d;
      background: #f5f7fa;
    }
  }
}
</style>
