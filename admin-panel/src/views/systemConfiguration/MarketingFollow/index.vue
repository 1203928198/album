<template>
  <div class="marketing-config-container">
    <el-row :gutter="20">
      <el-col :span="14">
        <el-card class="config-card" v-loading="loading">
          <template #header>
            <div class="card-header">
              <span>公众号关注配置</span>
              <el-switch
                v-model="form.isEnabled"
                :active-value="1"
                :inactive-value="0"
                active-text="开启"
                inactive-text="关闭"
                @change="handleStatusChange"
              />
            </div>
          </template>

          <el-form :model="form" label-width="120px" ref="formRef" :rules="rules">
            <el-form-item label="弹窗标题" prop="title">
              <el-input v-model="form.title" placeholder="请输入弹窗标题" />
            </el-form-item>

            <el-form-item label="引导文案" prop="guideText">
              <el-input
                type="textarea"
                v-model="form.guideText"
                :rows="3"
                placeholder="请输入引导文案"
              />
            </el-form-item>

            <el-form-item label="二维码图片" prop="qrCodeUrl">
              <el-upload
                class="avatar-uploader"
                :http-request="customUpload"
                :show-file-list="false"
                :before-upload="beforeAvatarUpload"
                name="file"
              >
                <el-image
                  v-if="previewQrCodeUrl"
                  :src="previewQrCodeUrl"
                  :preview-src-list="[previewQrCodeUrl]"
                  fit="contain"
                  class="avatar"
                >
                  <template #error>
                    <div class="image-error">二维码加载失败</div>
                  </template>
                </el-image>
                <el-icon v-else class="avatar-uploader-icon"><Plus /></el-icon>
              </el-upload>
              <div class="form-tip">建议尺寸: 320x320, 请上传公众号二维码</div>
            </el-form-item>

            <el-form-item label="展示逻辑" prop="displayLogic">
              <el-select v-model="form.displayLogic" placeholder="请选择展示逻辑" style="width: 100%">
                <el-option label="每次进入页面显示" value="ALWAYS" />
                <el-option label="每日仅显示一次" value="ONCE_DAILY" />
                <el-option label="仅首次进入显示" value="FIRST_TIME" />
              </el-select>
            </el-form-item>

            <el-form-item label="触发条件" prop="triggerCondition">
              <el-checkbox-group v-model="form.triggerCondition">
                <el-checkbox label="MINE_PAGE">“我的”页面进入时</el-checkbox>
                <el-checkbox label="ORDER_SUCCESS">订单支付成功后</el-checkbox>
              </el-checkbox-group>
            </el-form-item>

            <el-form-item label="修改备注" prop="remark">
              <el-input v-model="form.remark" placeholder="本次修改的简要说明" />
            </el-form-item>

            <el-form-item>
              <el-button type="primary" @click="handleSave" :loading="saving">保存配置</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>

      <el-col :span="10">
        <el-card class="history-card">
          <template #header>
            <div class="card-header">
              <span>版本记录</span>
            </div>
          </template>
          <el-table :data="pagedHistoryList" stripe size="small" height="500">
            <el-table-column prop="version" label="版本" width="60" />
            <el-table-column prop="remark" label="备注" show-overflow-tooltip />
            <el-table-column prop="createTime" label="修改时间" width="150" />
            <el-table-column label="操作" width="80">
              <template #default="scope">
                <el-button link type="primary" @click="handleRollback(scope.row)">回滚</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="history-pagination">
            <div class="history-summary">
              <span>总数 {{ historyTotal }}</span>
              <span>当前第 {{ historyPage }} 页</span>
              <span>共 {{ historyPageCount }} 页</span>
            </div>
            <el-pagination
              v-model:current-page="historyPage"
              v-model:page-size="historyPageSize"
              :page-sizes="[10, 20, 50]"
              :pager-count="5"
              :total="historyTotal"
              layout="sizes, prev, pager, next"
              @size-change="handleHistorySizeChange"
              @current-change="handleHistoryCurrentChange"
            />
            <div class="history-jumper">
              <span>前往</span>
              <el-input-number
                v-model="historyJumpPage"
                :min="1"
                :max="historyPageCount"
                :step="1"
                controls-position="right"
              />
              <span>页</span>
              <el-button @click="handleHistoryJump">跳转</el-button>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { getMarketingConfig, updateMarketingConfig, getMarketingHistory, rollbackMarketingConfig, upLoadImg } from '@/api/index'
import { resolveAssetUrl } from '@/utils'

const formRef = ref(null)
const loading = ref(false)
const saving = ref(false)
const historyList = ref([])
const historyPage = ref(1)
const historyPageSize = ref(10)
const historyTotal = ref(0)
const historyJumpPage = ref(1)

const form = reactive({
  title: '关注公众号',
  guideText: '长按识别二维码关注公众号\n获取最新动态与专属优惠',
  qrCodeUrl: '',
  displayLogic: 'ALWAYS',
  triggerCondition: ['MINE_PAGE'],
  isEnabled: 1,
  remark: ''
})

const rules = {
  title: [{ required: true, message: '请输入弹窗标题', trigger: 'blur' }],
  qrCodeUrl: [{ required: true, message: '请上传二维码图片', trigger: 'change' }]
}

const previewQrCodeUrl = computed(() => resolveAssetUrl(form.qrCodeUrl))
const pagedHistoryList = computed(() => historyList.value)
const historyPageCount = computed(() => Math.max(1, Math.ceil(historyTotal.value / historyPageSize.value)))

const loadData = async () => {
  loading.value = true
  try {
    const res = await getMarketingConfig('WECHAT_FOLLOW')
    const config = res.data?.data
    if (config && config.configContent) {
      const content = JSON.parse(config.configContent)
      Object.assign(form, content)
      // 确保触发条件始终是数组，防止 el-checkbox-group 报错
      if (!Array.isArray(form.triggerCondition)) {
        form.triggerCondition = ['MINE_PAGE']
      }
      form.isEnabled = config.isEnabled
    }
  } catch (error) {
    console.error('加载配置失败:', error)
  } finally {
    loading.value = false
  }
}

const loadHistory = async () => {
  try {
    const historyRes = await getMarketingHistory('WECHAT_FOLLOW', {
      current: historyPage.value,
      size: historyPageSize.value
    })
    const pageData = historyRes.data?.data || {}
    historyList.value = pageData.records || []
    historyTotal.value = pageData.total || 0
    historyJumpPage.value = historyPage.value
  } catch (error) {
    console.error('加载版本记录失败:', error)
    historyList.value = []
    historyTotal.value = 0
    historyJumpPage.value = 1
  }
}

const handleHistorySizeChange = (size) => {
  historyPageSize.value = size
  historyPage.value = 1
  loadHistory()
}

const handleHistoryCurrentChange = (page) => {
  historyPage.value = page
  historyJumpPage.value = page
  loadHistory()
}

const handleHistoryJump = () => {
  const targetPage = Math.min(historyPageCount.value, Math.max(1, Number(historyJumpPage.value) || 1))
  historyJumpPage.value = targetPage
  if (historyPage.value === targetPage) return
  historyPage.value = targetPage
  loadHistory()
}

const handleSave = async () => {
  await formRef.value.validate(async (valid) => {
    if (valid) {
      saving.value = true
      try {
        const content = { ...form }
        delete content.isEnabled
        delete content.remark
        
        const res = await updateMarketingConfig({
          configType: 'WECHAT_FOLLOW',
          configContent: JSON.stringify(content),
          isEnabled: form.isEnabled,
          remark: form.remark || '更新配置'
        })
        if (res.data?.success) {
          ElMessage.success('保存成功')
          form.remark = ''
          loadData()
          loadHistory()
        } else {
          ElMessage.error(res.data?.message || '保存失败')
        }
      } catch (error) {
        ElMessage.error(error.message || '保存失败')
      } finally {
        saving.value = false
      }
    }
  })
}

const handleStatusChange = async (val) => {
  try {
    const content = { ...form }
    delete content.isEnabled
    delete content.remark
    
    const res = await updateMarketingConfig({
      configType: 'WECHAT_FOLLOW',
      configContent: JSON.stringify(content),
      isEnabled: val,
      remark: val === 1 ? '开启功能' : '关闭功能'
    })
    if (res.data?.success) {
      ElMessage.success(val === 1 ? '已开启' : '已关闭')
      loadData()
      loadHistory()
    } else {
      throw new Error(res.data?.message || '状态更新失败')
    }
  } catch (error) {
    form.isEnabled = val === 1 ? 0 : 1
    ElMessage.error(error.message || '状态更新失败')
  }
}

const handleRollback = (row) => {
  ElMessageBox.confirm(`确定要回滚到版本 ${row.version} 吗？`, '警告', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning'
  }).then(async () => {
    try {
      const res = await rollbackMarketingConfig(row.id)
      if (res.data?.success) {
        ElMessage.success('回滚成功')
        loadData()
        loadHistory()
      } else {
        ElMessage.error(res.data?.message || '回滚失败')
      }
    } catch (error) {
      ElMessage.error(error.message || '回滚失败')
    }
  })
}

const customUpload = async (options) => {
  const formData = new FormData()
  formData.append('file', options.file)
  formData.append('path', 'marketing/follow')

  try {
    const response = await upLoadImg(formData)
    const body = response?.data
    const data = body?.data || {}
    if (body && body.code === 200) {
      form.qrCodeUrl = data.fileUrl || data.url || data.filePath || ''
      ElMessage.success('上传成功')
      options.onSuccess?.(body)
      return response
    }
    const errorMessage = body?.message || '上传失败'
    options.onError?.(new Error(errorMessage))
    ElMessage.error(errorMessage)
    return Promise.reject(new Error(errorMessage))
  } catch (error) {
    console.error('公众号二维码上传失败:', error)
    options.onError?.(error)
    ElMessage.error(error.message || '上传失败，请检查网络或图片权限')
    return Promise.reject(error)
  }
}

const beforeAvatarUpload = (file) => {
  const isLt2M = file.size / 1024 / 1024 < 2
  if (!isLt2M) {
    ElMessage.error('上传图片大小不能超过 2MB!')
  }
  return isLt2M
}

onMounted(() => {
  loadData()
  loadHistory()
})
</script>

<style scoped>
.marketing-config-container {
  padding: 10px;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.avatar-uploader .avatar {
  width: 120px;
  height: 120px;
  display: block;
  background: #f5f7fa;
}
.avatar-uploader-icon {
  font-size: 28px;
  color: #8c939d;
  width: 120px;
  height: 120px;
  text-align: center;
  border: 1px dashed #d9d9d9;
  border-radius: 8px;
  line-height: 120px;
}
.image-error {
  width: 120px;
  height: 120px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #909399;
  background: #f5f7fa;
  border-radius: 8px;
  font-size: 12px;
}
.form-tip {
  font-size: 12px;
  color: #999;
  margin-top: 5px;
}
.history-pagination {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  margin-top: 12px;
}
.history-summary {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
  color: #606266;
  font-size: 13px;
}
.history-pagination :deep(.el-pagination) {
  margin-left: auto;
}
.history-jumper {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.history-jumper :deep(.el-input-number) {
  width: 110px;
}
</style>
