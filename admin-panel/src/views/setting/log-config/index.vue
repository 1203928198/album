<template>
  <div class="log-config-container">
    <el-card class="log-config-card">
      <template #header>
        <div class="card-header">
          <span>日志配置</span>
          <div class="button-group">
            <el-button type="primary" size="small" @click="handleViewLogList">查看日志记录</el-button>
            <el-button @click="refreshList" style="margin-left: 10px;">刷新</el-button>
          </div>
<!--          <el-button type="primary" size="small" @click="handleSave">保存设置</el-button>-->
        </div>
      </template>

      <el-form :model="configForm" label-width="180px" label-position="left">
        <el-tabs v-model="activeTab">
          <!-- 用户端操作日志 -->
          <el-tab-pane label="用户端操作日志" name="userOperation">
            <el-alert
                title="记录用户的重要操作，如修改个人信息、购买商品、修改密码等"
                type="info"
                :closable="false"
                class="config-alert"
                style="margin-bottom: 20px;"
            />

            <el-form-item label="是否启用">
              <el-switch
                  v-model="configForm.userOperationEnabled"
                  :active-value="1"
                  :inactive-value="0"
                  @change="saveSettings(['log_user_operation_enabled'])"
              />
            </el-form-item>

            <el-form-item label="存储天数">
              <el-input-number
                  v-model="configForm.userOperationStoreDays"
                  :min="1"
                  :max="365"
                  controls-position="right"
                  style="width: 150px;"
                  @change="saveSettings(['log_user_operation_store_days'])"
              />
              <span class="unit">天</span>
              <span class="description">超过存储天数的日志将被自动清理</span>
            </el-form-item>

            <el-form-item label="记录IP">
              <el-switch
                  v-model="configForm.userOperationRecordIp"
                  :active-value="1"
                  :inactive-value="0"
                  @change="saveSettings(['log_user_operation_record_ip'])"
              />
            </el-form-item>

            <el-form-item label="记录设备信息">
              <el-switch
                  v-model="configForm.userOperationRecordDevice"
                  :active-value="1"
                  :inactive-value="0"
                  @change="saveSettings(['log_user_operation_record_device'])"
              />
            </el-form-item>

            <el-form-item label="记录操作类型">
              <el-checkbox-group
                  v-model="configForm.userOperationRecordTypes"
                  @change="saveSettings(['log_user_operation_record_types'])"
              >
                <el-checkbox value="login">登录/登出</el-checkbox>
                <el-checkbox value="profile">个人信息变更</el-checkbox>
                <el-checkbox value="password">密码修改</el-checkbox>
                <el-checkbox value="order">订单操作</el-checkbox>
                <el-checkbox value="payment">支付相关</el-checkbox>
                <el-checkbox value="account">账户变更</el-checkbox>
              </el-checkbox-group>
            </el-form-item>

            <el-form-item>
              <el-button type="success" @click="handleViewLogs('userOperation')">查看日志</el-button>
              <el-button type="primary" @click="handleExportLogs('userOperation')">导出日志</el-button>
              <el-button type="danger" @click="handleClearLogs('userOperation')">清理日志</el-button>
            </el-form-item>
          </el-tab-pane>

          <!-- 管理端操作日志 -->
          <el-tab-pane label="管理端操作日志" name="adminOperation">
            <el-alert
                title="记录管理员的操作，如编辑用户信息、审核提现、修改系统配置等"
                type="info"
                :closable="false"
                class="config-alert"
                style="margin-bottom: 20px;"
            />

            <el-form-item label="是否启用">
              <el-switch
                  v-model="configForm.adminOperationEnabled"
                  :active-value="1"
                  :inactive-value="0"
                  @change="saveSettings(['log_admin_operation_enabled'])"
              />
            </el-form-item>

            <el-form-item label="存储天数">
              <el-input-number
                  v-model="configForm.adminOperationStoreDays"
                  :min="1"
                  :max="730"
                  controls-position="right"
                  style="width: 150px;"
                  @change="saveSettings(['log_admin_operation_store_days'])"
              />
              <span class="unit">天</span>
              <span class="description">建议管理端日志保存更长时间</span>
            </el-form-item>

            <el-form-item label="记录IP">
              <el-switch
                  v-model="configForm.adminOperationRecordIp"
                  :active-value="1"
                  :inactive-value="0"
                  @change="saveSettings(['log_admin_operation_record_ip'])"
              />
            </el-form-item>

            <el-form-item label="记录设备信息">
              <el-switch
                  v-model="configForm.adminOperationRecordDevice"
                  :active-value="1"
                  :inactive-value="0"
                  @change="saveSettings(['log_admin_operation_record_device'])"
              />
            </el-form-item>

            <el-form-item label="记录操作类型">
              <el-checkbox-group
                  v-model="configForm.adminOperationRecordTypes"
                  @change="saveSettings(['log_admin_operation_record_types'])"
              >
                <el-checkbox value="login">登录/登出</el-checkbox>
                <el-checkbox value="user">用户管理</el-checkbox>
                <el-checkbox value="order">订单管理</el-checkbox>
                <el-checkbox value="payment">支付管理</el-checkbox>
                <el-checkbox value="withdrawal">提现管理</el-checkbox>
                <el-checkbox value="config">系统配置</el-checkbox>
                <el-checkbox value="product">商品管理</el-checkbox>
              </el-checkbox-group>
            </el-form-item>

            <el-form-item>
              <el-button type="success" @click="handleViewLogs('adminOperation')">查看日志</el-button>
              <el-button type="primary" @click="handleExportLogs('adminOperation')">导出日志</el-button>
              <el-button type="danger" @click="handleClearLogs('adminOperation')">清理日志</el-button>
            </el-form-item>
          </el-tab-pane>

          <!-- 用户端异常日志 -->
          <el-tab-pane label="用户端异常日志" name="userException">
            <el-alert
                title="记录用户端出现的异常情况，如支付失败、订单异常、接口报错等"
                type="warning"
                :closable="false"
                class="config-alert"
                style="margin-bottom: 20px;"
            />

            <el-form-item label="是否启用">
              <el-switch
                  v-model="configForm.userExceptionEnabled"
                  :active-value="1"
                  :inactive-value="0"
                  @change="saveSettings(['log_user_exception_enabled'])"
              />
            </el-form-item>

            <el-form-item label="存储天数">
              <el-input-number
                  v-model="configForm.userExceptionStoreDays"
                  :min="1"
                  :max="180"
                  controls-position="right"
                  style="width: 150px;"
                  @change="saveSettings(['log_user_exception_store_days'])"
              />
              <span class="unit">天</span>
            </el-form-item>

            <el-form-item label="记录详细错误">
              <el-switch
                  v-model="configForm.userExceptionRecordDetail"
                  :active-value="1"
                  :inactive-value="0"
                  @change="saveSettings(['log_user_exception_record_detail'])"
              />
              <span class="description">包括错误堆栈、请求参数等详细信息</span>
            </el-form-item>

            <el-form-item label="异常类型">
              <el-checkbox-group
                  v-model="configForm.userExceptionExceptionTypes"
                  @change="saveSettings(['log_user_exception_types'])"
              >
                <el-checkbox value="payment">支付异常</el-checkbox>
                <el-checkbox value="order">订单异常</el-checkbox>
                <el-checkbox value="api">接口异常</el-checkbox>
                <el-checkbox value="auth">认证异常</el-checkbox>
                <el-checkbox value="other">其他异常</el-checkbox>
              </el-checkbox-group>
            </el-form-item>

            <el-form-item label="异常通知">
              <el-switch
                  v-model="configForm.userExceptionNotificationEnabled"
                  :active-value="1"
                  :inactive-value="0"
                  @change="saveSettings(['log_user_exception_notification_enabled'])"
              />
              <template v-if="configForm.userExceptionNotificationEnabled === 1">
                <div class="sub-form-item">
                  <span class="sub-label">通知方式:</span>
                  <el-checkbox-group
                      v-model="configForm.userExceptionNotificationMethods"
                      @change="saveSettings(['log_user_exception_notification_methods'])"
                  >
                    <el-checkbox value="email">邮件</el-checkbox>
                    <el-checkbox value="sms">短信</el-checkbox>
                    <el-checkbox value="wechat">企业微信</el-checkbox>
                    <el-checkbox value="dingding">钉钉</el-checkbox>
                  </el-checkbox-group>
                </div>
                <div class="sub-form-item">
                  <span class="sub-label">接收邮箱:</span>
                  <el-input
                      v-model="configForm.userExceptionNotificationEmail"
                      placeholder="多个邮箱用英文逗号分隔"
                      style="width: 300px;"
                      @change="saveSettings(['log_user_exception_notification_email'])"
                  />
                </div>
                <div class="sub-form-item">
                  <span class="sub-label">通知级别:</span>
                  <el-select
                      v-model="configForm.userExceptionNotificationLevel"
                      style="width: 200px;"
                      @change="saveSettings(['log_user_exception_notification_level'])"
                  >
                    <el-option label="全部异常" value="all" />
                    <el-option label="严重异常" value="severe" />
                    <el-option label="频繁异常" value="frequent" />
                  </el-select>
                </div>
              </template>
            </el-form-item>

            <el-form-item>
              <el-button type="success" @click="handleViewLogs('userException')">查看日志</el-button>
              <el-button type="primary" @click="handleExportLogs('userException')">导出日志</el-button>
              <el-button type="danger" @click="handleClearLogs('userException')">清理日志</el-button>
            </el-form-item>
          </el-tab-pane>

          <!-- 管理端异常日志 -->
          <el-tab-pane label="管理端异常日志" name="adminException">
            <el-alert
                title="记录管理端的异常情况，如登录失败、越权操作、系统错误等"
                type="error"
                :closable="false"
                class="config-alert"
                style="margin-bottom: 20px;"
            />

            <el-form-item label="是否启用">
              <el-switch
                  v-model="configForm.adminExceptionEnabled"
                  :active-value="1"
                  :inactive-value="0"
                  @change="saveSettings(['log_admin_exception_enabled'])"
              />
            </el-form-item>

            <el-form-item label="存储天数">
              <el-input-number
                  v-model="configForm.adminExceptionStoreDays"
                  :min="7"
                  :max="365"
                  controls-position="right"
                  style="width: 150px;"
                  @change="saveSettings(['log_admin_exception_store_days'])"
              />
              <span class="unit">天</span>
            </el-form-item>

            <el-form-item label="记录IP">
              <el-switch
                  v-model="configForm.adminExceptionRecordIp"
                  :active-value="1"
                  :inactive-value="0"
                  @change="saveSettings(['log_admin_exception_record_ip'])"
              />
            </el-form-item>

            <el-form-item label="异常类型">
              <el-checkbox-group
                  v-model="configForm.adminExceptionExceptionTypes"
                  @change="saveSettings(['log_admin_exception_types'])"
              >
                <el-checkbox value="login">登录异常</el-checkbox>
                <el-checkbox value="permission">权限异常</el-checkbox>
                <el-checkbox value="operation">操作异常</el-checkbox>
                <el-checkbox value="system">系统异常</el-checkbox>
              </el-checkbox-group>
            </el-form-item>

            <el-form-item label="安全告警">
              <el-switch
                  v-model="configForm.adminExceptionSecurityAlertEnabled"
                  :active-value="1"
                  :inactive-value="0"
                  @change="saveSettings(['log_admin_exception_security_alert_enabled'])"
              />
              <template v-if="configForm.adminExceptionSecurityAlertEnabled === 1">
                <div class="sub-form-item">
                  <span class="sub-label">告警条件:</span>
                  <el-checkbox-group
                      v-model="configForm.adminExceptionSecurityAlertConditions"
                      @change="saveSettings(['log_admin_exception_security_alert_conditions'])"
                  >
                    <el-checkbox value="multipleLoginFailure">多次登录失败</el-checkbox>
                    <el-checkbox value="unauthorizedAccess">非授权访问</el-checkbox>
                    <el-checkbox value="suspiciousIp">可疑IP访问</el-checkbox>
                    <el-checkbox value="abnormalTime">非常规时间操作</el-checkbox>
                  </el-checkbox-group>
                </div>
                <div class="sub-form-item">
                  <span class="sub-label">登录失败阈值:</span>
                  <el-input-number
                      v-model="configForm.adminExceptionSecurityAlertLoginFailureThreshold"
                      :min="3"
                      :max="10"
                      controls-position="right"
                      style="width: 100px;"
                      @change="saveSettings(['log_admin_exception_security_alert_login_failure_threshold'])"
                  />
                  <span class="unit">次</span>
                </div>
                <div class="sub-form-item">
                  <span class="sub-label">告警接收方式:</span>
                  <el-checkbox-group
                      v-model="configForm.adminExceptionSecurityAlertMethods"
                      @change="saveSettings(['log_admin_exception_security_alert_methods'])"
                  >
                    <el-checkbox value="email">邮件</el-checkbox>
                    <el-checkbox value="sms">短信</el-checkbox>
                    <el-checkbox value="phone">电话</el-checkbox>
                  </el-checkbox-group>
                </div>
                <div class="sub-form-item">
                  <span class="sub-label">接收邮箱:</span>
                  <el-input
                      v-model="configForm.adminExceptionSecurityAlertEmail"
                      placeholder="多个邮箱用英文逗号分隔"
                      style="width: 300px;"
                      @change="saveSettings(['log_admin_exception_security_alert_email'])"
                  />
                </div>
                <div class="sub-form-item">
                  <span class="sub-label">接收手机:</span>
                  <el-input
                      v-model="configForm.adminExceptionSecurityAlertPhone"
                      placeholder="多个手机号用英文逗号分隔"
                      style="width: 300px;"
                      @change="saveSettings(['log_admin_exception_security_alert_phone'])"
                  />
                </div>
              </template>
            </el-form-item>

            <el-form-item>
              <el-button type="success" @click="handleViewLogs('adminException')">查看日志</el-button>
              <el-button type="primary" @click="handleExportLogs('adminException')">导出日志</el-button>
              <el-button type="danger" @click="handleClearLogs('adminException')">清理日志</el-button>
            </el-form-item>
          </el-tab-pane>
        </el-tabs>
      </el-form>
    </el-card>

    <!-- 日志查看对话框 -->
    <el-dialog v-model="logDialogVisible" :title="logDialogTitle" width="80%">
      <div class="log-search-bar">
        <el-date-picker
            v-model="logSearchDate"
            type="daterange"
            range-separator="至"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="margin-right: 10px;"
        />
        <el-select v-model="logSearchType" placeholder="日志类型" style="width: 150px; margin-right: 10px;">
          <el-option v-for="option in currentLogTypeOptions" :key="option.value" :label="option.label" :value="option.value" />
        </el-select>
        <el-input v-model="logSearchKeyword" placeholder="搜索关键词" style="width: 200px; margin-right: 10px;" />
        <el-button type="primary" @click="searchLogs">搜索</el-button>
        <el-button @click="resetLogSearch">重置</el-button>
      </div>

      <el-table :data="logTableData" border style="width: 100%" max-height="500">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="timestamp" label="时间" width="180" sortable />
        <el-table-column prop="type" label="类型" width="120">
          <template #default="scope">
            <el-tag :type="getLogTypeTag(scope.row.type)">{{ getLogTypeLabel(scope.row.type) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="user" label="用户" width="120" />
        <el-table-column prop="action" label="操作/异常" min-width="150" />
        <el-table-column prop="ip" label="IP地址" width="140" />
        <el-table-column prop="device" label="设备" width="100" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="scope">
            <el-tag :type="scope.row.status === 'success' ? 'success' : 'danger'">
              {{ scope.row.status === 'success' ? '成功' : '失败' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="100" fixed="right">
          <template #default="scope">
            <el-button type="primary" size="small" @click="viewLogDetail(scope.row)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="log-pagination">
        <el-pagination
            background
            layout="total, sizes, prev, pager, next"
            :total="logTotal"
            :page-size="logPageSize"
            :current-page="logCurrentPage"
            @size-change="handleLogSizeChange"
            @current-change="handleLogCurrentChange"
        />
      </div>
    </el-dialog>

    <!-- 日志详情对话框 -->
    <el-dialog v-model="logDetailVisible" title="日志详情" width="50%">
      <div class="log-detail">
        <div class="log-detail-item" v-for="(value, key) in currentLogDetail" :key="key">
          <div class="log-detail-label">{{ getLogDetailLabel(key) }}:</div>
          <div class="log-detail-value" :class="{ 'log-detail-json': isJsonValue(value) }">
            <pre v-if="isJsonValue(value)">{{ formatJson(value) }}</pre>
            <span v-else>{{ value }}</span>
          </div>
        </div>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useRouter } from 'vue-router'
import { updateLogConfig, getLogs, exportLogs, clearLogs, getSystemConfig, addSystemConfig } from '@/api'

const router = useRouter()

// 当前活动标签页
const activeTab = ref('userOperation')

// 配置表单 - 使用扁平化结构以匹配后端配置
const configForm = reactive({
  // 用户端操作日志
  userOperationEnabled: 1,
  userOperationStoreDays: 0,
  userOperationRecordIp: 1,
  userOperationRecordDevice: 1,
  userOperationRecordTypes: ['login', 'profile', 'password', 'order', 'payment', 'account'],

  // 管理端操作日志
  adminOperationEnabled: 1,
  adminOperationStoreDays: 0,
  adminOperationRecordIp: 1,
  adminOperationRecordDevice: 1,
  adminOperationRecordTypes: ['login', 'user', 'order', 'payment', 'withdrawal', 'config', 'product'],

  // 用户端异常日志
  userExceptionEnabled: 1,
  userExceptionStoreDays: 0,
  userExceptionRecordDetail: 1,
  userExceptionExceptionTypes: ['payment', 'order', 'api', 'auth', 'other'],
  userExceptionNotificationEnabled: 1,
  userExceptionNotificationMethods: ['email', 'wechat'],
  userExceptionNotificationEmail: 'admin@example.com',
  userExceptionNotificationLevel: 'severe',

  // 管理端异常日志
  adminExceptionEnabled: 1,
  adminExceptionStoreDays: 0,
  adminExceptionRecordIp: 1,
  adminExceptionExceptionTypes: ['login', 'permission', 'operation', 'system'],
  adminExceptionSecurityAlertEnabled: 1,
  adminExceptionSecurityAlertConditions: ['multipleLoginFailure', 'unauthorizedAccess', 'suspiciousIp'],
  adminExceptionSecurityAlertLoginFailureThreshold: 5,
  adminExceptionSecurityAlertMethods: ['email', 'sms'],
  adminExceptionSecurityAlertEmail: 'admin@example.com,security@example.com',
  adminExceptionSecurityAlertPhone: '13800138000'
})

// 日志查看对话框
const logDialogVisible = ref(false)
const logDialogTitle = ref('')
const currentLogType = ref('')
const logSearchDate = ref([])
const logSearchType = ref('')
const logSearchKeyword = ref('')
const logTableData = ref([])
const logTotal = ref(0)
const logPageSize = ref(10)
const logCurrentPage = ref(1)

// 日志类型选项映射
const logTypeOptions = {
  userOperation: [
    { label: '登录/登出', value: 'login' },
    { label: '个人信息变更', value: 'profile' },
    { label: '密码修改', value: 'password' },
    { label: '订单操作', value: 'order' },
    { label: '支付相关', value: 'payment' },
    { label: '账户变更', value: 'account' }
  ],
  adminOperation: [
    { label: '登录/登出', value: 'login' },
    { label: '用户管理', value: 'user' },
    { label: '订单管理', value: 'order' },
    { label: '支付管理', value: 'payment' },
    { label: '提现管理', value: 'withdrawal' },
    { label: '系统配置', value: 'config' },
    { label: '商品管理', value: 'product' }
  ],
  userException: [
    { label: '支付异常', value: 'payment' },
    { label: '订单异常', value: 'order' },
    { label: '接口异常', value: 'api' },
    { label: '认证异常', value: 'auth' },
    { label: '其他异常', value: 'other' }
  ],
  adminException: [
    { label: '登录异常', value: 'login' },
    { label: '权限异常', value: 'permission' },
    { label: '操作异常', value: 'operation' },
    { label: '系统异常', value: 'system' }
  ]
}

// 当前日志类型的选项
const currentLogTypeOptions = computed(() => {
  return logTypeOptions[currentLogType.value] || []
})

// 日志详情对话框
const logDetailVisible = ref(false)
const currentLogDetail = ref({})

// 查询日志配置
const fetchLogConfig = () => {
  getSystemConfig(4).then(res => {
    if(res.data && res.data.code === 200) {
      if (res.data.data) {
        // 根据 configKey 分别赋值到对应的字段
        res.data.data.forEach(item => {
          switch(item.configKey) {
              // 用户端操作日志
            case 'log_user_operation_enabled':
              configForm.userOperationEnabled = parseInt(item.configValue) || 0;
              break;
            case 'log_user_operation_store_days':
              configForm.userOperationStoreDays = parseInt(item.configValue) || 0;
              break;
            case 'log_user_operation_record_ip':
              configForm.userOperationRecordIp = parseInt(item.configValue) || 0;
              break;
            case 'log_user_operation_record_device':
              configForm.userOperationRecordDevice = parseInt(item.configValue) || 0;
              break;
            case 'log_user_operation_record_types':
              try {
                configForm.userOperationRecordTypes = JSON.parse(item.configValue) || [];
              } catch (e) {
                configForm.userOperationRecordTypes = item.configValue ? item.configValue.split(',') : [];
              }
              break;

              // 管理端操作日志
            case 'log_admin_operation_enabled':
              configForm.adminOperationEnabled = parseInt(item.configValue) || 0;
              break;
            case 'log_admin_operation_store_days':
              configForm.adminOperationStoreDays = parseInt(item.configValue) || 0;
              break;
            case 'log_admin_operation_record_ip':
              configForm.adminOperationRecordIp = parseInt(item.configValue) || 0;
              break;
            case 'log_admin_operation_record_device':
              configForm.adminOperationRecordDevice = parseInt(item.configValue) || 0;
              break;
            case 'log_admin_operation_record_types':
              try {
                configForm.adminOperationRecordTypes = JSON.parse(item.configValue) || [];
              } catch (e) {
                configForm.adminOperationRecordTypes = item.configValue ? item.configValue.split(',') : [];
              }
              break;

              // 用户端异常日志
            case 'log_user_exception_enabled':
              configForm.userExceptionEnabled = parseInt(item.configValue) || 0;
              break;
            case 'log_user_exception_store_days':
              configForm.userExceptionStoreDays = parseInt(item.configValue) || 0;
              break;
            case 'log_user_exception_record_detail':
              configForm.userExceptionRecordDetail = parseInt(item.configValue) || 0;
              break;
            case 'log_user_exception_types':
              try {
                configForm.userExceptionExceptionTypes = JSON.parse(item.configValue) || [];
              } catch (e) {
                configForm.userExceptionExceptionTypes = item.configValue ? item.configValue.split(',') : [];
              }
              break;
            case 'log_user_exception_notification_enabled':
              configForm.userExceptionNotificationEnabled = parseInt(item.configValue) || 0;
              break;
            case 'log_user_exception_notification_methods':
              try {
                configForm.userExceptionNotificationMethods = JSON.parse(item.configValue) || [];
              } catch (e) {
                configForm.userExceptionNotificationMethods = item.configValue ? item.configValue.split(',') : [];
              }
              break;
            case 'log_user_exception_notification_email':
              configForm.userExceptionNotificationEmail = item.configValue || '';
              break;
            case 'log_user_exception_notification_level':
              configForm.userExceptionNotificationLevel = item.configValue || 'severe';
              break;

              // 管理端异常日志
            case 'log_admin_exception_enabled':
              configForm.adminExceptionEnabled = parseInt(item.configValue) || 0;
              break;
            case 'log_admin_exception_store_days':
              configForm.adminExceptionStoreDays = parseInt(item.configValue) || 0;
              break;
            case 'log_admin_exception_record_ip':
              configForm.adminExceptionRecordIp = parseInt(item.configValue) || 0;
              break;
            case 'log_admin_exception_types':
              try {
                configForm.adminExceptionExceptionTypes = JSON.parse(item.configValue) || [];
              } catch (e) {
                configForm.adminExceptionExceptionTypes = item.configValue ? item.configValue.split(',') : [];
              }
              break;
            case 'log_admin_exception_security_alert_enabled':
              configForm.adminExceptionSecurityAlertEnabled = parseInt(item.configValue) || 0;
              break;
            case 'log_admin_exception_security_alert_conditions':
              try {
                configForm.adminExceptionSecurityAlertConditions = JSON.parse(item.configValue) || [];
              } catch (e) {
                configForm.adminExceptionSecurityAlertConditions = item.configValue ? item.configValue.split(',') : [];
              }
              break;
            case 'log_admin_exception_security_alert_login_failure_threshold':
              configForm.adminExceptionSecurityAlertLoginFailureThreshold = parseInt(item.configValue) || 5;
              break;
            case 'log_admin_exception_security_alert_methods':
              try {
                configForm.adminExceptionSecurityAlertMethods = JSON.parse(item.configValue) || [];
              } catch (e) {
                configForm.adminExceptionSecurityAlertMethods = item.configValue ? item.configValue.split(',') : [];
              }
              break;
            case 'log_admin_exception_security_alert_email':
              configForm.adminExceptionSecurityAlertEmail = item.configValue || '';
              break;
            case 'log_admin_exception_security_alert_phone':
              configForm.adminExceptionSecurityAlertPhone = item.configValue || '';
              break;
          }
        });
      }
    }
  }).catch(error => {
    console.error('获取日志配置失败:', error);
    ElMessage.error('获取日志配置失败');
  })
}

// 保存设置 - 参考payment-config页面的实现方式
const saveSettings = (specificKeys = null) => {
  let saveData;

  if (specificKeys && Array.isArray(specificKeys) && specificKeys.length > 0) {
    // 只保存指定的配置项
    saveData = specificKeys.map(key => {
      const configMap = {
        // 用户端操作日志
        'log_user_operation_enabled': configForm.userOperationEnabled,
        'log_user_operation_store_days': configForm.userOperationStoreDays,
        'log_user_operation_record_ip': configForm.userOperationRecordIp,
        'log_user_operation_record_device': configForm.userOperationRecordDevice,
        'log_user_operation_record_types': JSON.stringify(configForm.userOperationRecordTypes),

        // 管理端操作日志
        'log_admin_operation_enabled': configForm.adminOperationEnabled,
        'log_admin_operation_store_days': configForm.adminOperationStoreDays,
        'log_admin_operation_record_ip': configForm.adminOperationRecordIp,
        'log_admin_operation_record_device': configForm.adminOperationRecordDevice,
        'log_admin_operation_record_types': JSON.stringify(configForm.adminOperationRecordTypes),

        // 用户端异常日志
        'log_user_exception_enabled': configForm.userExceptionEnabled,
        'log_user_exception_store_days': configForm.userExceptionStoreDays,
        'log_user_exception_record_detail': configForm.userExceptionRecordDetail,
        'log_user_exception_types': JSON.stringify(configForm.userExceptionExceptionTypes),
        'log_user_exception_notification_enabled': configForm.userExceptionNotificationEnabled,
        'log_user_exception_notification_methods': JSON.stringify(configForm.userExceptionNotificationMethods),
        'log_user_exception_notification_email': configForm.userExceptionNotificationEmail,
        'log_user_exception_notification_level': configForm.userExceptionNotificationLevel,

        // 管理端异常日志
        'log_admin_exception_enabled': configForm.adminExceptionEnabled,
        'log_admin_exception_store_days': configForm.adminExceptionStoreDays,
        'log_admin_exception_record_ip': configForm.adminExceptionRecordIp,
        'log_admin_exception_types': JSON.stringify(configForm.adminExceptionExceptionTypes),
        'log_admin_exception_security_alert_enabled': configForm.adminExceptionSecurityAlertEnabled,
        'log_admin_exception_security_alert_conditions': JSON.stringify(configForm.adminExceptionSecurityAlertConditions),
        'log_admin_exception_security_alert_login_failure_threshold': configForm.adminExceptionSecurityAlertLoginFailureThreshold,
        'log_admin_exception_security_alert_methods': JSON.stringify(configForm.adminExceptionSecurityAlertMethods),
        'log_admin_exception_security_alert_email': configForm.adminExceptionSecurityAlertEmail,
        'log_admin_exception_security_alert_phone': configForm.adminExceptionSecurityAlertPhone
      };

      return {
        configKey: key,
        configValue: configMap[key]
      };
    });
  } else {
    // 保存所有配置项（默认行为）
    saveData = [
      // 用户端操作日志
      { configKey: 'log_user_operation_enabled', configValue: configForm.userOperationEnabled },
      { configKey: 'log_user_operation_store_days', configValue: configForm.userOperationStoreDays },
      { configKey: 'log_user_operation_record_ip', configValue: configForm.userOperationRecordIp },
      { configKey: 'log_user_operation_record_device', configValue: configForm.userOperationRecordDevice },
      { configKey: 'log_user_operation_record_types', configValue: JSON.stringify(configForm.userOperationRecordTypes) },

      // 管理端操作日志
      { configKey: 'log_admin_operation_enabled', configValue: configForm.adminOperationEnabled },
      { configKey: 'log_admin_operation_store_days', configValue: configForm.adminOperationStoreDays },
      { configKey: 'log_admin_operation_record_ip', configValue: configForm.adminOperationRecordIp },
      { configKey: 'log_admin_operation_record_device', configValue: configForm.adminOperationRecordDevice },
      { configKey: 'log_admin_operation_record_types', configValue: JSON.stringify(configForm.adminOperationRecordTypes) },

      // 用户端异常日志
      { configKey: 'log_user_exception_enabled', configValue: configForm.userExceptionEnabled },
      { configKey: 'log_user_exception_store_days', configValue: configForm.userExceptionStoreDays },
      { configKey: 'log_user_exception_record_detail', configValue: configForm.userExceptionRecordDetail },
      { configKey: 'log_user_exception_types', configValue: JSON.stringify(configForm.userExceptionExceptionTypes) },
      { configKey: 'log_user_exception_notification_enabled', configValue: configForm.userExceptionNotificationEnabled },
      { configKey: 'log_user_exception_notification_methods', configValue: JSON.stringify(configForm.userExceptionNotificationMethods) },
      { configKey: 'log_user_exception_notification_email', configValue: configForm.userExceptionNotificationEmail },
      { configKey: 'log_user_exception_notification_level', configValue: configForm.userExceptionNotificationLevel },

      // 管理端异常日志
      { configKey: 'log_admin_exception_enabled', configValue: configForm.adminExceptionEnabled },
      { configKey: 'log_admin_exception_store_days', configValue: configForm.adminExceptionStoreDays },
      { configKey: 'log_admin_exception_record_ip', configValue: configForm.adminExceptionRecordIp },
      { configKey: 'log_admin_exception_types', configValue: JSON.stringify(configForm.adminExceptionExceptionTypes) },
      { configKey: 'log_admin_exception_security_alert_enabled', configValue: configForm.adminExceptionSecurityAlertEnabled },
      { configKey: 'log_admin_exception_security_alert_conditions', configValue: JSON.stringify(configForm.adminExceptionSecurityAlertConditions) },
      { configKey: 'log_admin_exception_security_alert_login_failure_threshold', configValue: configForm.adminExceptionSecurityAlertLoginFailureThreshold },
      { configKey: 'log_admin_exception_security_alert_methods', configValue: JSON.stringify(configForm.adminExceptionSecurityAlertMethods) },
      { configKey: 'log_admin_exception_security_alert_email', configValue: configForm.adminExceptionSecurityAlertEmail },
      { configKey: 'log_admin_exception_security_alert_phone', configValue: configForm.adminExceptionSecurityAlertPhone }
    ];
  }

  // 调用后端API保存数据
  addSystemConfig(saveData).then(res => {
    if(res.data && res.data.code === 200) {
      ElMessage.success('设置保存成功');
    }
  }).catch(error => {
    ElMessage.error('设置保存失败: ' + error.message);
  });
}

// 保存设置
const handleSave = () => {
  // 保存所有设置
  saveSettings();
}

// 查看日志
const handleViewLogs = (logType) => {
  logDialogTitle.value = getLogTypeTitle(logType)
  currentLogType.value = logType
  logSearchDate.value = []
  logSearchType.value = ''
  logSearchKeyword.value = ''
  logCurrentPage.value = 1

  loadLogs()
  logDialogVisible.value = true
}

// 获取日志类型标题
const getLogTypeTitle = (logType) => {
  const titles = {
    userOperation: '用户端操作日志',
    adminOperation: '管理端操作日志',
    userException: '用户端异常日志',
    adminException: '管理端异常日志'
  }
  return titles[logType] || '系统日志'
}

// 加载日志数据 - 生产级真实API调用
const loadLogs = async () => {
  try {
    // 构建查询参数 - 匹配后端OperationLogQueryDTO
    const params = {
      logType: currentLogType.value,
      page: logCurrentPage.value,
      limit: logPageSize.value,  // 后端使用limit而不是pageSize
      startTime: logSearchDate.value && logSearchDate.value[0] ? logSearchDate.value[0] : null,
      endTime: logSearchDate.value && logSearchDate.value[1] ? logSearchDate.value[1] : null,
      operationType: logSearchType.value || null,  // 后端使用operationType而不是type
      keyword: logSearchKeyword.value || null
    }

    // 调用真实API获取日志列表
    const response = await getLogs(params)

    if (response.data && response.data.code === 200 && response.data.data) {
      const data = response.data.data

      // 格式化数据映射到前端表格格式
      // 【容器字段修复】列表容器应读 items：getLogs → GET /admin/logs/list（api/index.js:860，URL 已由
      // api 侧修好，原先的 /setting/logs 后端不存在），返回 schema = ResultPageResultOperationLogDTO
      // ⇒ com.example.ht.common.PageResult ⇒ 列表字段是 items、总数是 total（PageResult.java:13,19）。
      // 后端 AdminOperationLogController.getLogList → Result<PageResult<OperationLogDTO>>
      // （AdminOperationLogController.java:35-47），OperationLogServiceImpl.java:117-122
      // new PageResult<>(dtoList, total, current, size)：只装 items，**没有 list**。
      // 原先读 data.list 恒 undefined → 即使 code=200、data 有值，列表也恒空。list/records 仅作兜底保留。
      logTableData.value = (data.items || data.list || data.records || []).map(log => ({
        id: log.id,
        timestamp: log.createTime || '',
        type: log.operationType || '',
        user: log.userName || '',
        action: log.action || '',
        ip: log.ipAddress || '',
        device: log.device || '',
        status: log.status || 'unknown',
        // 详情字段
        userId: log.userId,
        requestMethod: log.requestMethod,
        requestUrl: log.requestUrl,
        requestParams: log.requestParams,
        responseData: log.responseData,
        deviceInfo: log.deviceInfo,
        userAgent: log.userAgent,
        errorMessage: log.errorMessage,
        stackTrace: log.stackTrace,
        duration: log.duration,
        module: log.module
      }))

      // 更新分页总数
      logTotal.value = data.total || 0
    } else {
      ElMessage.error(response.data?.message || '获取日志列表失败')
      logTableData.value = []
      logTotal.value = 0
    }
  } catch (error) {
    console.error('加载日志失败:', error)
    ElMessage.error('网络错误，请稍后重试')
    logTableData.value = []
    logTotal.value = 0
  }
}

// 搜索日志
const searchLogs = () => {
  logCurrentPage.value = 1
  loadLogs()
}

// 重置搜索条件
const resetLogSearch = () => {
  logSearchDate.value = []
  logSearchType.value = ''
  logSearchKeyword.value = ''
  logCurrentPage.value = 1
  loadLogs()
}

// 分页相关处理
const handleLogSizeChange = (size) => {
  logPageSize.value = size
  loadLogs()
}

const handleLogCurrentChange = (page) => {
  logCurrentPage.value = page
  loadLogs()
}

// 导出日志 - 生产级真实API调用
const handleExportLogs = async (logType) => {
  try {
    const params = {
      logType,
      startTime: logSearchDate.value && logSearchDate.value[0] ? logSearchDate.value[0] : null,
      endTime: logSearchDate.value && logSearchDate.value[1] ? logSearchDate.value[1] : null,
      operationType: logSearchType.value || null,
      keyword: logSearchKeyword.value || null
    }

    // 调用真实API导出日志
    const response = await exportLogs(params)

    // 处理导出文件下载
    const url = window.URL.createObjectURL(new Blob([response.data]))
    const link = document.createElement('a')
    link.href = url
    link.setAttribute('download', `${getLogTypeTitle(logType)}_${new Date().toISOString().split('T')[0]}.xlsx`)
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)

    ElMessage.success('日志导出成功')
  } catch (error) {
    console.error('导出日志失败:', error)
    ElMessage.error('导出日志失败: ' + (error.message || '网络错误'))
  }
}

// 清理日志 - 生产级真实API调用
const handleClearLogs = (logType) => {
  ElMessageBox.confirm(
      `确定要清理${getLogTypeTitle(logType)}吗？清理后将无法恢复。`,
      '警告',
      {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }
  ).then(async () => {
    try {
      // 调用真实API清理日志
      const response = await clearLogs({ logType })

      if (response.data && response.data.code === 200) {
        ElMessage.success(`${getLogTypeTitle(logType)}已清理`)
        // 刷新日志列表
        if (logDialogVisible.value && currentLogType.value === logType) {
          loadLogs()
        }
      } else {
        throw new Error(response.data?.message || '清理失败')
      }
    } catch (error) {
      console.error('清理日志失败:', error)
      ElMessage.error('清理日志失败: ' + (error.message || '网络错误'))
    }
  }).catch(() => {})
}

// 获取日志类型标签样式
const getLogTypeTag = (type) => {
  const typeMap = {
    // 用户操作类型
    login: 'info',
    profile: 'success',
    password: 'warning',
    order: 'primary',
    payment: 'success',
    account: 'warning',

    // 管理员操作类型
    user: 'primary',
    withdrawal: 'danger',
    config: 'info',
    product: 'success',

    // 异常类型
    api: 'danger',
    auth: 'warning',
    permission: 'danger',
    operation: 'warning',
    system: 'danger',

    // 默认
    default: 'info'
  }

  return typeMap[type] || typeMap.default
}

// 获取日志类型显示标签
const getLogTypeLabel = (type) => {
  // 合并所有日志类型选项
  const allOptions = [
    ...logTypeOptions.userOperation,
    ...logTypeOptions.adminOperation,
    ...logTypeOptions.userException,
    ...logTypeOptions.adminException
  ]

  // 查找匹配的选项
  const option = allOptions.find(opt => opt.value === type)
  return option ? option.label : type
}

// 查看日志详情 - 使用真实后端数据
const viewLogDetail = (log) => {
  // 直接使用从后端获取的真实数据，无需添加模拟数据
  currentLogDetail.value = {
    id: log.id,
    timestamp: log.timestamp,
    type: log.type,
    user: log.user,
    userId: log.userId,
    action: log.action,
    ip: log.ip,
    device: log.device,
    deviceInfo: log.deviceInfo,
    status: log.status,
    requestMethod: log.requestMethod,
    requestUrl: log.requestUrl,
    requestParams: log.requestParams,
    responseData: log.responseData,
    errorMessage: log.errorMessage,
    stackTrace: log.stackTrace,
    duration: log.duration,
    module: log.module,
    userAgent: log.userAgent
  }

  logDetailVisible.value = true
}

// 获取日志详情字段标签
const getLogDetailLabel = (key) => {
  const labels = {
    id: 'ID',
    timestamp: '时间',
    type: '类型',
    user: '用户',
    userId: '用户ID',
    action: '操作/异常',
    ip: 'IP地址',
    device: '设备',
    deviceInfo: '设备详情',
    status: '状态',
    details: '详细信息',
    requestData: '请求数据',
    responseData: '响应数据',
    errorMessage: '错误信息',
    stackTrace: '堆栈跟踪',
    duration: '耗时(ms)',
    module: '模块',
    url: '请求URL',
    method: '请求方法',
    userAgent: '用户代理'
  }

  return labels[key] || key
}

// 判断值是否为JSON对象或数组
const isJsonValue = (value) => {
  return typeof value === 'object' && value !== null
}

// 格式化JSON显示
const formatJson = (value) => {
  return JSON.stringify(value, null, 2)
}

// 查看日志记录列表
const handleViewLogList = () => {
  router.push({ name: 'LogList' })
}

//刷新方法
const refreshList = () => {
  fetchLogConfig()
}
// 组件加载时初始化数据
onMounted(() => {
  fetchLogConfig()
})
</script>

<style lang="scss" scoped>
.log-config-container {
  padding: 20px;

  .log-config-card {
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;

      .button-group {
        display: flex;
        align-items: center;
        gap: 10px;
      }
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

  .log-search-bar {
    margin-bottom: 20px;
    display: flex;
    align-items: center;
  }

  .log-pagination {
    margin-top: 20px;
    display: flex;
    justify-content: center;
  }

  .log-detail {
    max-height: 400px;
    overflow-y: auto;

    .log-detail-item {
      margin-bottom: 12px;
      display: flex;

      .log-detail-label {
        width: 120px;
        font-weight: bold;
        color: #606266;
      }

      .log-detail-value {
        flex: 1;

        &.log-detail-json {
          background-color: #f5f7fa;
          padding: 8px;
          border-radius: 4px;
          overflow-x: auto;

          pre {
            margin: 0;
            white-space: pre-wrap;
          }
        }
      }
    }
  }
}
</style>
