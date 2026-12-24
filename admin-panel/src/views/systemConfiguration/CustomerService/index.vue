<template>
  <div class="marketing-config-container">
    <el-row :gutter="20">
      <el-col :span="16">
        <el-card class="config-card" v-loading="loading">
          <template #header>
            <div class="card-header">
              <span>客服配置</span>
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
            <el-form-item label="客服展示项" prop="items">
              <div class="items-toolbar">
                <span class="form-tip">
                  小程序「我的 - 客服」按这里的排序展示。配置了展示项后，上方「联系方式 / 客服跳转链接」不再生效
                </span>
                <el-button type="primary" plain size="small" @click="addItem">新增一项</el-button>
              </div>
              <el-table :data="form.items" border size="small" style="width: 100%">
                <el-table-column label="类型" width="120">
                  <template #default="{ row }">
                    <el-select v-model="row.type" size="small">
                      <el-option label="QQ" value="QQ" />
                      <el-option label="QQ交流群" value="QQ_GROUP" />
                      <el-option label="微信客服" value="WECHAT" />
                      <el-option label="自定义" value="CUSTOM" />
                    </el-select>
                  </template>
                </el-table-column>
                <el-table-column label="名称" min-width="110">
                  <template #default="{ row }">
                    <el-input v-model="row.name" size="small" placeholder="官方QQ" />
                  </template>
                </el-table-column>
                <el-table-column label="展示内容" min-width="120">
                  <template #default="{ row }">
                    <el-input v-model="row.value" size="small" placeholder="QQ号/群号/电话/文本" />
                  </template>
                </el-table-column>
                <el-table-column label="点击跳转链接" min-width="150">
                  <template #default="{ row }">
                    <el-input v-model="row.jumpUrl" size="small" placeholder="可留空，留空则复制内容" />
                  </template>
                </el-table-column>
                <el-table-column label="二维码（仅微信客服）" width="170">
                  <template #default="{ row }">
                    <div v-if="row.type === 'WECHAT'" class="item-qr-cell">
                      <el-tooltip :content="row.qrCodeUrl || '点击上传二维码'" placement="top">
                        <el-upload
                          class="item-qr-uploader"
                          :http-request="(options) => customUpload(options, row)"
                          :show-file-list="false"
                          :before-upload="beforeAvatarUpload"
                          name="file"
                        >
                          <el-image
                            v-if="row.qrCodeUrl"
                            :src="resolveAssetUrl(row.qrCodeUrl)"
                            :preview-src-list="[resolveAssetUrl(row.qrCodeUrl)]"
                            fit="contain"
                            class="item-qr"
                          />
                          <el-icon v-else class="item-qr-placeholder"><Plus /></el-icon>
                        </el-upload>
                      </el-tooltip>
                      <div class="item-qr-actions">
                        <span class="qr-state">{{ row.qrCodeUrl ? '已配置' : '未上传' }}</span>
                        <el-button v-if="row.qrCodeUrl" link type="danger" size="small" @click="row.qrCodeUrl = ''">清除</el-button>
                      </div>
                    </div>
                    <span v-else class="form-tip">—</span>
                  </template>
                </el-table-column>
                <el-table-column label="启用" width="70">
                  <template #default="{ row }">
                    <el-switch v-model="row.enabled" />
                  </template>
                </el-table-column>
                <el-table-column label="排序" width="100">
                  <template #default="{ row }">
                    <el-input-number v-model="row.sort" :min="0" :step="1" size="small" controls-position="right" />
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="80" fixed="right">
                  <template #default="{ $index }">
                    <el-button link type="danger" @click="removeItem($index)">删除</el-button>
                  </template>
                </el-table-column>
              </el-table>
            </el-form-item>

            <el-form-item label="修改备注" prop="remark">
              <el-input v-model="form.remark"  />
            </el-form-item>

            <el-form-item>
              <el-button type="primary" @click="handleSave" :loading="saving">保存配置</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>

      <el-col :span="8">
        <el-card class="history-card">
          <template #header>
            <div class="card-header">
              <span>版本记录</span>
            </div>
          </template>
          <el-table :data="pagedHistoryList" stripe size="small" height="500">
            <el-table-column prop="version" label="版本" width="60" />
            <el-table-column prop="remark" label="备注" show-overflow-tooltip />
            <el-table-column
              prop="createTime"
              label="修改时间"
              width="150"
              class-name="history-time-cell"
              :formatter="formatDateTime"
            />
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

const CONFIG_TYPE = 'CUSTOMER_SERVICE'
// 客服展示项类型（与小程序 customer-service.vue 的图标/点击行为对应）
const ITEM_TYPES = ['QQ', 'QQ_GROUP', 'WECHAT', 'CUSTOM']

const formRef = ref(null)
const loading = ref(false)
const saving = ref(false)
const historyList = ref([])
const historyPage = ref(1)
const historyPageSize = ref(10)
const historyTotal = ref(0)
const historyJumpPage = ref(1)

const form = reactive({
  // 客服展示项：小程序完全按 items 渲染（旧的 contact / serviceUrl 已废弃）
  items: [],
  isEnabled: 0,
  remark: ''
})

const rules = {
  items: [
    {
      validator: (rule, value, callback) => {
        if (!value || value.length === 0) {
          callback(new Error('请至少配置一项客服展示项'))
          return
        }
        callback()
      },
      trigger: 'change'
    }
  ]
}

// 后端 LocalDateTime 序列化成 2026-10-27T22:18:22，表格里转成 2026-10-27 22:18:22
const formatDateTime = (row, column, value) => {
  if (!value) return '-'
  return String(value).replace('T', ' ').replace(/\.\d+/, '').slice(0, 19)
}

const pagedHistoryList = computed(() => historyList.value)
const historyPageCount = computed(() => Math.max(1, Math.ceil(historyTotal.value / historyPageSize.value)))

const loadData = async () => {
  loading.value = true
  try {
    const res = await getMarketingConfig(CONFIG_TYPE)
    const config = res.data?.data
    if (config) {
      // configContent 约定结构 { items }，与小程序 utils/customerServiceConfig.js 一致
      let content = {}
      if (config.configContent) {
        try {
          content = JSON.parse(config.configContent) || {}
        } catch (e) {
          console.warn('configContent 解析失败', e)
        }
      }
      form.items = Array.isArray(content.items)
        ? content.items.map((item, index) => normalizeItem(item, index))
        : []
      form.isEnabled = Number(config.isEnabled) === 1 ? 1 : 0
    }
  } catch (error) {
    console.error('加载客服配置失败:', error)
  } finally {
    loading.value = false
  }
}

const loadHistory = async () => {
  try {
    const historyRes = await getMarketingHistory(CONFIG_TYPE, {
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

const buildPayload = (isEnabled, remark) => ({
  configType: CONFIG_TYPE,
  configContent: JSON.stringify({
    // 空行不提交；sort 用表格里填的值，小程序端按它升序展示
    items: form.items
      .filter((item) => item.name || item.value || item.qrCodeUrl)
      .map((item) => ({
        type: item.type,
        name: item.name,
        value: item.value,
        jumpUrl: item.jumpUrl,
        qrCodeUrl: item.qrCodeUrl,
        enabled: item.enabled !== false,
        sort: Number(item.sort) || 0
      }))
  }),
  isEnabled,
  remark
})

// 展示项字段归一化（后端 configContent 是自由 JSON，缺字段时补默认值）
const normalizeItem = (item = {}, index = 0) => ({
  type: ITEM_TYPES.includes(item.type) ? item.type : 'CUSTOM',
  name: item.name || '',
  value: item.value || '',
  jumpUrl: item.jumpUrl || '',
  qrCodeUrl: item.qrCodeUrl || '',
  enabled: item.enabled !== false,
  sort: Number.isFinite(Number(item.sort)) ? Number(item.sort) : index
})

const addItem = () => {
  form.items.push({
    type: 'CUSTOM',
    name: '',
    value: '',
    jumpUrl: '',
    qrCodeUrl: '',
    enabled: true,
    sort: form.items.length
  })
}

const removeItem = (index) => {
  form.items.splice(index, 1)
}

// 二维码上传（与公众号关注配置同一上传接口）
const customUpload = async (options, row) => {
  const formData = new FormData()
  formData.append('file', options.file)
  formData.append('path', 'marketing/customer-service')

  try {
    const response = await upLoadImg(formData)
    const body = response?.data
    const data = body?.data || {}
    if (body && body.code === 200) {
      row.qrCodeUrl = data.fileUrl || data.url || data.filePath || ''
      ElMessage.success('上传成功')
      options.onSuccess?.(body)
      return response
    }
    const errorMessage = body?.message || '上传失败'
    options.onError?.(new Error(errorMessage))
    ElMessage.error(errorMessage)
    return Promise.reject(new Error(errorMessage))
  } catch (error) {
    console.error('客服二维码上传失败:', error)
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

const handleSave = async () => {
  await formRef.value.validate(async (valid) => {
    if (!valid) return
    saving.value = true
    try {
      const res = await updateMarketingConfig(buildPayload(form.isEnabled, form.remark || '更新客服配置'))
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
  })
}

const handleStatusChange = async (val) => {
  try {
    const res = await updateMarketingConfig(buildPayload(val, val === 1 ? '开启客服配置' : '关闭客服配置'))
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
.form-tip {
  font-size: 12px;
  color: #999;
  margin-top: 5px;
  line-height: 1.5;
}
.items-toolbar {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  margin-bottom: 8px;
  width: 100%;
}
.item-qr-uploader :deep(.el-upload) {
  width: 48px;
  height: 48px;
  border: 1px dashed #d9d9d9;
  border-radius: 4px;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
}
.item-qr {
  width: 44px;
  height: 44px;
}
.item-qr-placeholder {
  font-size: 18px;
  color: #8c939d;
}
.item-qr-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}
.item-qr-actions {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  line-height: 1.4;
}
.qr-state {
  font-size: 12px;
  color: #909399;
}
/* 版本记录时间列：窄列下单行显示，避免折成两行 */
.history-card :deep(.history-time-cell .cell) {
  font-size: 12px;
  white-space: nowrap;
  padding: 0 6px;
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
