<template>
  <div class="payment-provider-container">
    <el-card class="payment-provider-card">
      <template #header>
        <div class="card-header">
          <span>支付服务商配置</span>
          <el-button type="primary" size="small" @click="handleAddProvider">添加服务商</el-button>
        </div>
      </template>

      <el-alert
        title="支付服务商用于整合多种支付渠道，商家开通支付时将通过默认服务商的API接口进行对接"
        type="info"
        :closable="false"
        class="provider-alert"
        style="margin-bottom: 20px;"
      />

      <el-table :data="providerList" border style="width: 100%">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column label="服务商" min-width="180">
          <template #default="scope">
            <div class="provider-info">
              <span>{{ scope.row.channelName }}</span>
              <el-tag v-if="scope.row.sortOrder === 0" type="danger" size="small" style="margin-left: 8px;">默认</el-tag>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="channelCode" label="渠道编码" width="150" />
        <el-table-column prop="appId" label="应用ID" width="150">
          <template #default="scope">
            <span>{{ maskSensitiveInfo(scope.row.appId) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="notifyUrl" label="回调地址" min-width="220" />
        <el-table-column prop="supportedPayments" label="支持支付方式" min-width="150">
          <template #default="scope">
            <span>{{ formatPaymentMethods(scope.row.supportedPayments) }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="isEnabled" label="状态" width="100">
          <template #default="scope">
            <el-switch
              v-model="scope.row.isEnabled"
              :active-value="1"
              :inactive-value="0"
              @change="handleStatusChange(scope.row)"
            />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="260" fixed="right">
          <template #default="scope">
            <el-button size="small" type="primary" @click="handleEdit(scope.row)">编辑</el-button>
            <el-button 
              size="small" 
              type="success" 
              @click="handleSetDefault(scope.row)" 
              :disabled="scope.row.sortOrder === 0 || scope.row.isEnabled !== 1">
              设为默认
            </el-button>
            <el-button size="small" type="danger" @click="handleDelete(scope.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="provider-stats" v-if="providerList.length > 0">
        <div class="stats-item">
          <div class="stats-label">服务商总数:</div>
          <div class="stats-value">{{ providerList.length }}</div>
        </div>
        <div class="stats-item">
          <div class="stats-label">启用服务商:</div>
          <div class="stats-value">{{ providerList.filter(p => p.isEnabled === 1).length }}</div>
        </div>
        <div class="stats-item">
          <div class="stats-label">默认服务商:</div>
          <div class="stats-value">{{ getDefaultProviderName() }}</div>
        </div>
      </div>
    </el-card>

    <!-- 添加/编辑支付服务商对话框 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑支付服务商' : '添加支付服务商'"
      width="550px"
    >
      <el-form
        ref="providerFormRef"
        :model="providerForm"
        :rules="providerRules"
        label-width="100px"
        style="max-height: 650px; overflow-y: auto;"
      >
        <el-form-item label="服务商名称" prop="channelName">
          <el-input v-model="providerForm.channelName" placeholder="请输入服务商名称" />
        </el-form-item>
        
        <el-form-item label="渠道编码" prop="channelCode">
          <el-input v-model="providerForm.channelCode" placeholder="如: WECHAT_MP, ALIPAY_MP" />
        </el-form-item>
        
        <el-form-item label="商户号" prop="merchantNo">
          <el-input v-model="providerForm.merchantNo" placeholder="请输入商户号" />
        </el-form-item>
        
        <el-form-item label="应用ID" prop="appId">
          <el-input v-model="providerForm.appId" placeholder="请输入应用ID / API Key" />
        </el-form-item>
        
        <el-form-item label="应用密钥">
          <el-input
            v-model="providerForm.appSecret"
            placeholder="请输入应用密钥（可选）"
            type="password"
            show-password
          />
        </el-form-item>
        
        <el-form-item label="服务号应用ID" prop="serviceAppId">
          <el-input v-model="providerForm.serviceAppId" placeholder="请输入服务号应用ID" />
        </el-form-item>

        <el-form-item label="私钥" prop="privateKey">
          <el-input
            v-model="providerForm.privateKey"
            placeholder="请输入私钥"
            type="password"
            show-password
          />
        </el-form-item>

        <el-form-item label="公钥" prop="publicKey">
          <el-input
            v-model="providerForm.publicKey"
            placeholder="请输入公钥"
            type="password"
            show-password
          />
        </el-form-item>

        
        <el-form-item label="回调地址" prop="notifyUrl">
          <el-input v-model="providerForm.notifyUrl" placeholder="请输入回调地址" />
        </el-form-item>
        
        <el-form-item label="支付方式" prop="supportedPayments">
          <el-checkbox-group v-model="providerForm.supportedPayments">
            <el-checkbox label="wechat">微信支付</el-checkbox>
            <el-checkbox label="alipay">支付宝</el-checkbox>
            <el-checkbox label="unionpay">银联</el-checkbox>
            <el-checkbox label="bankcard">银行卡</el-checkbox>
            <el-checkbox label="qqpay">QQ钱包</el-checkbox>
            <el-checkbox label="jdpay">京东支付</el-checkbox>
            <el-checkbox label="paypal">PayPal</el-checkbox>
          </el-checkbox-group>
        </el-form-item>
        
        <el-form-item label="签名方式" prop="signType">
          <el-select v-model="providerForm.signType" placeholder="请选择签名方式" style="width: 100%;">
            <el-option label="MD5" value="MD5" />
            <el-option label="RSA" value="RSA" />
            <el-option label="RSA2" value="RSA2" />
            <el-option label="HMAC-SHA256" value="HMAC-SHA256" />
          </el-select>
        </el-form-item>
        
        <el-form-item label="状态">
          <el-radio-group v-model="providerForm.isEnabled">
            <el-radio :label="1">启用</el-radio>
            <el-radio :label="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="dialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitProviderForm">确认</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { getPaymentProviders, updatePaymentProvider, deletePaymentProvider, addPaymentProvider, setDefaultProvider } from '@/api'

// 支付服务商列表
const providerList = ref([])
const isEdit = ref(false)
const dialogVisible = ref(false)
const providerFormRef = ref(null)
const formActiveTab = ref('basic')

// 支付方式选项
const paymentOptions = [
  { label: '微信支付', value: 'wechat' },
  { label: '支付宝', value: 'alipay' },
  { label: '银联', value: 'unionpay' },
  { label: '银行卡', value: 'bankcard' },
  { label: 'QQ钱包', value: 'qqpay' },
  { label: '京东支付', value: 'jdpay' },
  { label: 'PayPal', value: 'paypal' }
]

// 支付服务商表单 - 与后端 PaymentChannelConfig 实体对应
const providerForm = reactive({
  id: '',
  channelCode: '',      // 渠道编码
  channelName: '',      // 渠道名称
  merchantNo: '',       // 商户号
  appId: '',            // 应用ID
  appSecret: '',        // 应用密钥
  serviceAppId: '',     // 服务号应用ID
  privateKey: '',       // 私钥
  publicKey: '',        // 公钥
  signType: 'MD5',      // 签名方式
  notifyUrl: '',        // 回调地址
  isEnabled: 1,         // 是否启用：0-禁用，1-启用
  sortOrder: 99,        // 排序（0表示默认）
  supportedPayments: ['wechat']  // 前端扩展字段
})

// 表单验证规则
const providerRules = {
  channelName: [
    { required: true, message: '请输入服务商名称', trigger: 'blur' }
  ],
  channelCode: [
    { required: true, message: '请输入渠道编码', trigger: 'blur' }
  ],
  merchantNo: [
    { required: true, message: '请输入商户号', trigger: 'blur' }
  ],
  appId: [
    { required: true, message: '请输入应用ID', trigger: 'blur' }
  ],
  privateKey: [
    { required: true, message: '请输入私钥', trigger: 'blur' }
  ],
  publicKey: [
    { required: true, message: '请输入公钥', trigger: 'blur' }
  ],
  notifyUrl: [
    { required: true, message: '请输入回调地址', trigger: 'blur' }
  ],
  signType: [
    { required: true, message: '请选择签名方式', trigger: 'change' }
  ],
  supportedPayments: [
    { required: true, message: '请选择支持的支付方式', trigger: 'change', type: 'array', min: 1 }
  ]
}

// 隐藏敏感信息
const maskSensitiveInfo = (info) => {
  if (!info) return '';
  if (info.length <= 8) {
    return '****' + info.substring(info.length - 4);
  }
  return info.substring(0, 4) + '****' + info.substring(info.length - 4);
};

// 格式化支付方式显示
const formatPaymentMethods = (payments) => {
  if (!payments) return '-';
  const paymentMap = {
    'wechat': '微信',
    'alipay': '支付宝',
    'unionpay': '银联',
    'bankcard': '银行卡',
    'qqpay': 'QQ钱包',
    'jdpay': '京东',
    'paypal': 'PayPal'
  };
  return payments.split(',').map(p => paymentMap[p] || p).join('、');
};

// 获取默认服务商名称
const getDefaultProviderName = () => {
  const defaultProvider = providerList.value.find(p => p.sortOrder === 0);
  return defaultProvider ? defaultProvider.channelName : '未设置';
}

// 获取支付服务商列表
const fetchProviderList = () => {
  getPaymentProviders().then(response => {
    providerList.value = response.data.data || []
  }).catch(error => {
    ElMessage.error('获取支付服务商列表失败: ' + error.message)
  })
}

// 添加支付服务商
const handleAddProvider = () => {
  isEdit.value = false
  
  // 重置表单
  providerForm.id = ''
  providerForm.channelCode = ''
  providerForm.channelName = ''
  providerForm.merchantNo = ''
  providerForm.appId = ''
  providerForm.appSecret = ''
  providerForm.serviceAppId = ''
  providerForm.privateKey = ''
  providerForm.publicKey = ''
  providerForm.signType = 'MD5'
  providerForm.notifyUrl = ''
  providerForm.isEnabled = 1
  providerForm.sortOrder = 99
  providerForm.supportedPayments = ['wechat']
  
  dialogVisible.value = true
  setTimeout(() => {
    providerFormRef.value?.clearValidate()
  }, 0)
}

// 编辑支付服务商
const handleEdit = (row) => {
  isEdit.value = true

  // 直接赋值后端返回的数据到表单
  providerForm.id = row.id
  providerForm.channelCode = row.channelCode || ''
  providerForm.channelName = row.channelName || ''
  providerForm.merchantNo = row.merchantNo || ''
  providerForm.appId = row.appId || ''
  providerForm.appSecret = row.appSecret || ''
  providerForm.serviceAppId = row.serviceAppId || ''
  providerForm.privateKey = row.privateKey || ''
  providerForm.publicKey = row.publicKey || ''
  providerForm.signType = row.signType || 'MD5'
  providerForm.notifyUrl = row.notifyUrl || ''
  providerForm.isEnabled = row.isEnabled ?? 1
  providerForm.sortOrder = row.sortOrder ?? 99
  // 后端返回逗号分隔字符串，需转为数组
  providerForm.supportedPayments = row.supportedPayments ? row.supportedPayments.split(',') : ['wechat']

  dialogVisible.value = true
}

// 设为默认服务商
const handleSetDefault = (row) => {
  ElMessageBox.confirm(
    `确定要将 "${row.channelName}" 设为默认支付服务商吗？之前的默认服务商将被取消默认状态。`,
    '设置默认服务商',
    {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    }
  ).then(() => {
    // 调用API设置默认服务商
    setDefaultProvider(row.id).then(() => {
      ElMessage.success(`已将 "${row.channelName}" 设为默认支付服务商`);
      // 刷新列表
      fetchProviderList();
    }).catch(error => {
      ElMessage.error('设置默认服务商失败: ' + error.message);
    });
  }).catch(() => {});
}

// 状态变更处理
const handleStatusChange = (row) => {
  const newStatus = row.isEnabled === 1 ? 0 : 1;
  
  // 如果禁用了默认服务商，给出警告
  if (newStatus === 0 && row.sortOrder === 0) {
    ElMessageBox.confirm(
      '您正在禁用默认支付服务商，这将导致商家无法开通支付，确定要继续吗？',
      '警告',
      {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }
    ).then(() => {
      updateProviderStatus(row, newStatus);
    }).catch(() => {
      // 取消操作，不做任何事
    });
  } else {
    updateProviderStatus(row, newStatus);
  }
}

// 更新服务商状态
const updateProviderStatus = (row, newStatus) => {
  updatePaymentProvider(row.id, { isEnabled: newStatus }).then(() => {
    row.isEnabled = newStatus;
    ElMessage.success(`服务商 "${row.channelName}" 状态已更新为 ${newStatus === 1 ? '启用' : '禁用'}`);
  }).catch(error => {
    ElMessage.error('更新状态失败: ' + error.message);
  });
}

// 删除支付服务商
const handleDelete = (row) => {
  if (row.sortOrder === 0) {
    ElMessage.warning('默认服务商不能删除，请先将其他服务商设为默认');
    return;
  }
  
  ElMessageBox.confirm(
    `确定要删除支付服务商 "${row.channelName}" 吗？删除后将无法恢复。`,
    '警告',
    {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    }
  ).then(() => {
    deletePaymentProvider(row.id).then(() => {
      // 从列表中移除该服务商
      const index = providerList.value.findIndex(item => item.id === row.id);
      if (index !== -1) {
        providerList.value.splice(index, 1);
      }
      ElMessage.success(`支付服务商 "${row.channelName}" 已删除`);
    }).catch(error => {
      ElMessage.error('删除失败: ' + error.message);
    });
  }).catch(() => {});
}

// 提交表单
const submitProviderForm = () => {
  providerFormRef.value?.validate((valid) => {
    if (valid) {
      // 构建后端需要的数据格式
      const formData = {
        id: providerForm.id,
        channelCode: providerForm.channelCode,
        channelName: providerForm.channelName,
        merchantNo: providerForm.merchantNo,
        appId: providerForm.appId,
        appSecret: providerForm.appSecret,
        serviceAppId: providerForm.serviceAppId,
        privateKey: providerForm.privateKey,
        publicKey: providerForm.publicKey,
        signType: providerForm.signType,
        notifyUrl: providerForm.notifyUrl,
        isEnabled: providerForm.isEnabled,
        sortOrder: providerForm.sortOrder,
        supportedPayments: providerForm.supportedPayments.join(',')  // 数组转逗号分隔字符串
      };
      
      if (isEdit.value) {
        // 编辑现有服务商
        updatePaymentProvider(formData.id, formData).then(() => {
          dialogVisible.value = false;
          ElMessage.success('支付服务商信息已更新');
          // 刷新列表
          fetchProviderList();
        }).catch(error => {
          ElMessage.error('更新失败: ' + (error.response?.data?.message || error.message));
        });
      } else {
        // 添加新服务商
        addPaymentProvider(formData).then(() => {
          dialogVisible.value = false;
          ElMessage.success('支付服务商添加成功');
          // 刷新列表
          fetchProviderList();
        }).catch(error => {
          ElMessage.error('添加失败: ' + (error.response?.data?.message || error.message));
        });
      }
    } else {
      return false;
    }
  });
}

// 初始化获取数据
onMounted(() => {
  fetchProviderList()
})
</script>

<style lang="scss" scoped>
.payment-provider-container {
  padding: 20px;
  
  .payment-provider-card {
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
    
    .provider-info {
      display: flex;
      align-items: center;
    }
    
    .provider-stats {
      display: flex;
      margin-top: 20px;
      padding: 15px;
      background-color: #f5f7fa;
      border-radius: 4px;
      
      .stats-item {
        display: flex;
        margin-right: 30px;
        
        .stats-label {
          font-weight: bold;
          margin-right: 5px;
        }
        
        .stats-value {
          color: #409EFF;
        }
      }
    }
  }
}
</style> 