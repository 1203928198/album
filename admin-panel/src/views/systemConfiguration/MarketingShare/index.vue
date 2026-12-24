<template>
  <div class="marketing-share-container">
    <el-row :gutter="20">
      <el-col :span="14">
        <el-card class="config-card" v-loading="loading">
          <template #header>
            <div class="card-header">
              <span>微信分享SDK配置</span>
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

          <el-alert type="info" :closable="false" show-icon class="tip-alert">
            <template #title>
              <div class="tip-line">分享标题支持占位符：<b>{shopName}</b> 店铺名、<b>{productName}</b> 商品名。</div>
              <div class="tip-line">封面图片由 APP 端处理：商品取主图，店铺动态生成。</div>
            </template>
          </el-alert>

          <el-form :model="form" label-width="140px">
            <el-form-item label="开放平台AppID" prop="openAppId">
              <el-input v-model="form.openAppId" placeholder="微信开放平台 AppID" clearable />
            </el-form-item>
            <el-form-item label="开放平台AppSecret" prop="openAppSecret">
              <el-input
                v-model="form.openAppSecret"
                type="password"
                show-password
                placeholder="微信开放平台 AppSecret"
                clearable
              />
            </el-form-item>
            <el-form-item label="小程序AppID" prop="miniProgramAppId">
              <el-input v-model="form.miniProgramAppId" placeholder="目标小程序 AppID" clearable />
            </el-form-item>
            <el-form-item label="小程序原始ID" prop="miniProgramOriginalId">
              <el-input v-model="form.miniProgramOriginalId" placeholder="APP分享小程序卡片" clearable />
            </el-form-item>
            <el-form-item label="默认跳转path" prop="defaultPath">
              <el-input v-model="form.defaultPath" placeholder="如 /pages/index/index" clearable />
            </el-form-item>
            <el-form-item label="分享标题" prop="title">
              <el-input
                v-model="form.title"
                placeholder="如：{shopName}的相册，{productName}等你"
                maxlength="60"
                show-word-limit
                clearable
              />
            </el-form-item>
            <el-form-item label="分享描述" prop="summary">
              <el-input
                v-model="form.summary"
                type="textarea"
                :rows="3"
                placeholder="选填"
                maxlength="120"
                show-word-limit
              />
            </el-form-item>
            <el-form-item label="修改备注">
              <el-input v-model="form.remark" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="saving" @click="handleSave">保存配置</el-button>
              <el-button @click="loadData">重新加载</el-button>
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
            <el-table-column label="修改时间" width="150">
              <template #default="{ row }">{{ formatHistoryTime(row.createTime) }}</template>
            </el-table-column>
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
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getMarketingConfig,
  updateMarketingConfig,
  getMarketingHistory,
  rollbackMarketingConfig
} from '@/api/index'

const SDK_FIELDS = [
  'openAppId',
  'openAppSecret',
  'miniProgramAppId',
  'miniProgramOriginalId',
  'defaultPath',
  'title',
  'summary'
]

const loading = ref(false)
const saving = ref(false)
const historyList = ref([])
const historyPage = ref(1)
const historyPageSize = ref(10)
const historyTotal = ref(0)
const historyJumpPage = ref(1)

const form = reactive({
  openAppId: '',
  openAppSecret: '',
  miniProgramAppId: '',
  miniProgramOriginalId: '',
  defaultPath: '',
  title: '',
  summary: '',
  isEnabled: 0,
  remark: ''
})

const buildConfigContent = () => {
  const content = {}
  SDK_FIELDS.forEach((key) => {
    content[key] = form[key] || ''
  })
  return content
}

const formatHistoryTime = (value) => (value ? String(value).replace('T', ' ') : '-')

const pagedHistoryList = computed(() => historyList.value)
const historyPageCount = computed(() =>
  Math.max(1, Math.ceil(historyTotal.value / historyPageSize.value))
)

const loadData = async () => {
  loading.value = true
  try {
    const res = await getMarketingConfig('SHARE')
    const config = res.data?.data
    SDK_FIELDS.forEach((key) => {
      form[key] = ''
    })
    form.remark = ''
    if (config) {
      form.isEnabled = config.isEnabled ?? 0
      if (config.configContent) {
        let content = {}
        try {
          content = JSON.parse(config.configContent) || {}
        } catch (e) {
          console.warn('分享SDK配置 JSON 解析失败，按空配置处理:', e)
          content = {}
        }
        SDK_FIELDS.forEach((key) => {
          form[key] = content[key] || ''
        })
      }
    }
  } catch (error) {
    console.error('加载分享SDK配置失败:', error)
  } finally {
    loading.value = false
  }
}

const loadHistory = async () => {
  try {
    const historyRes = await getMarketingHistory('SHARE', {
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
  const targetPage = Math.min(
    historyPageCount.value,
    Math.max(1, Number(historyJumpPage.value) || 1)
  )
  historyJumpPage.value = targetPage
  if (historyPage.value === targetPage) return
  historyPage.value = targetPage
  loadHistory()
}

const submitConfig = async (isEnabled, remark) => {
  const res = await updateMarketingConfig({
    configType: 'SHARE',
    configContent: JSON.stringify(buildConfigContent()),
    isEnabled,
    remark
  })
  if (!res.data?.success) {
    throw new Error(res.data?.message || '保存失败')
  }
}

const handleSave = async () => {
  saving.value = true
  try {
    await submitConfig(form.isEnabled, form.remark || '更新微信分享SDK配置')
    ElMessage.success('保存成功')
    form.remark = ''
    loadData()
    loadHistory()
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

const handleStatusChange = async (val) => {
  try {
    await submitConfig(val, val === 1 ? '开启分享SDK配置' : '关闭分享SDK配置')
    ElMessage.success(val === 1 ? '已开启' : '已关闭')
    loadData()
    loadHistory()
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

onMounted(() => {
  loadData()
  loadHistory()
})
</script>

<style scoped>
.marketing-share-container {
  padding: 10px;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.tip-alert {
  margin-bottom: 12px;
}

.tip-line {
  line-height: 1.8;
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
