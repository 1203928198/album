<template>
  <div class="storage-package-container">
    <!-- 默认赠送空间 -->
    <el-card style="margin-bottom: 20px;">
      <template #header>
        <div class="card-header">
          <span>基础配额</span>
          <el-button type="primary" :loading="quotaSaving" @click="handleSaveQuota">保存</el-button>
        </div>
      </template>
      <el-form label-width="160px">
        <el-form-item label="默认赠送空间(GB)">
          <el-input-number
            v-model="defaultStorageQuotaGb"
            :min="0"
            :max="10000"
            :step="10"
            style="width: 200px"
          />
          <span class="form-tip" style="margin-left: 12px;">非会员和会员用户的基础存储空间（会员 = 此值 + 套餐配额）</span>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card>
      <template #header>
        <div class="card-header">
          <span>存储套餐管理</span>
          <div>
            <el-button type="primary" @click="handleAdd">添加套餐</el-button>
            <el-button @click="loadData">刷新</el-button>
          </div>
        </div>
      </template>

      <el-table :data="tableData" border stripe v-loading="loading">
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="name" label="套餐名称" min-width="140" />
        <el-table-column prop="storageGb" label="容量(GB)" width="100" align="center" />
        <el-table-column prop="price" label="售价(元)" width="100" align="center" />
        <el-table-column prop="originalPrice" label="原价(元)" width="100" align="center">
          <template #default="{ row }">
            {{ row.originalPrice || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="description" label="描述" min-width="160" show-overflow-tooltip />
        <!--
          道具ID（微信虚拟支付道具ID）= storage_package.mp_product_id。
          后端 GET /admin/storage-package/list 返回 mpProductId（只在管理端返回，
          用户端 /storage/packages 不暴露）。值完全由甲方自己填：不预设、不自动生成。
        -->
        <el-table-column label="道具ID" min-width="120">
          <template #default="{ row }">
            <span v-if="row.mpProductId" class="prop-id-text">{{ row.mpProductId }}</span>
            <el-tag v-else type="info" size="small">未绑定</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="durationType" label="时长" width="90" align="center">
          <template #default="{ row }">
            {{ durationTextMap[row.durationType] || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="sortOrder" label="排序" width="70" align="center" />
        <el-table-column prop="status" label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'">
              {{ row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" align="center">
          <template #default="{ row }">
            <el-button size="small" type="primary" link @click="handleEdit(row)">编辑</el-button>
            <el-button size="small" :type="row.status === 1 ? 'warning' : 'success'" link @click="handleToggleStatus(row)">
              {{ row.status === 1 ? '禁用' : '启用' }}
            </el-button>
            <el-popconfirm title="确定删除此套餐？" @confirm="handleDelete(row.id)">
              <template #reference>
                <el-button size="small" type="danger" link>删除</el-button>
              </template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <!-- 新增/编辑弹框 -->
    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="500px" destroy-on-close>
      <el-form :model="form" label-width="100px" :rules="rules" ref="formRef">
        <el-form-item label="套餐名称" prop="name">
          <el-input v-model="form.name" placeholder="如：10GB扩容包" />
        </el-form-item>
        <!--
          道具ID：由甲方自己填写（不预设、不自动生成），可留空、可清空。
          需要先在微信虚拟支付后台「道具管理」把道具建好，这里填该道具的道具ID
          （字符串，如 storage200）。留空保存 = 未绑定（库里存 NULL）。
        -->
        <el-form-item label="道具ID" prop="mpProductId">
          <el-input
              v-model="form.mpProductId"
              placeholder="可留空。填微信虚拟支付后台「道具管理」里的道具ID（字符串）"
              maxlength="32"
              clearable
          />
          <div class="form-tip">
            只允许字母/数字/下划线，最长 32 个字符；留空 = 未绑定，不填不影响其它功能。同一道具ID不能给两个套餐用。
          </div>
        </el-form-item>
        <el-form-item label="容量(GB)" prop="storageGb">
          <el-input-number v-model="form.storageGb" :min="1" :max="10000" :step="10" />
        </el-form-item>
        <el-form-item label="售价(元)" prop="price">
          <el-input-number v-model="form.price" :min="0.01" :precision="2" :step="1" />
        </el-form-item>
        <el-form-item label="原价(元)">
          <el-input-number v-model="form.originalPrice" :min="0" :precision="2" :step="1" />
          <div class="form-tip">显示划线价，不填则不显示</div>
        </el-form-item>
        <el-form-item label="时长类型" prop="durationType">
          <el-select v-model="form.durationType" placeholder="请选择时长类型" style="width: 200px;">
            <el-option label="周" :value="1" />
            <el-option label="月" :value="2" />
            <el-option label="季" :value="3" />
            <el-option label="半年" :value="4" />
            <el-option label="年" :value="5" />
            <el-option label="2年" :value="6" />
            <el-option label="3年" :value="7" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="2" placeholder="套餐描述（可选）" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortOrder" :min="0" :max="999" />
          <div class="form-tip">越小越靠前</div>
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="禁用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSubmit" :loading="submitting">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import request from '@/utils/request'
import { getSystemConfigByKey, addSystemConfig } from '@/api/index.js'
import { ElMessage } from 'element-plus'

const loading = ref(false)
const submitting = ref(false)
const tableData = ref([])
const defaultStorageQuotaGb = ref(0)
const quotaSaving = ref(false)
const dialogVisible = ref(false)
const dialogTitle = ref('添加套餐')
const formRef = ref(null)

const durationTextMap = {
  1: '周',
  2: '月',
  3: '季',
  4: '半年',
  5: '年',
  6: '2年',
  7: '3年'
}

const form = reactive({
  id: null,
  name: '',
  storageGb: 10,
  price: 9.9,
  originalPrice: null,
  description: '',
  sortOrder: 0,
  status: 1,
  durationType: 2,
  // 微信虚拟支付道具ID：默认空（不预设、不自动生成），甲方自己填
  mpProductId: ''
})

// 道具ID 规则（与后端 storage_package.mp_product_id varchar(32) 对齐）
const MP_PRODUCT_ID_MAX = 32
const MP_PRODUCT_ID_RE = /^[A-Za-z0-9_]+$/

/** 校验道具ID：可留空；填了则只允许字母/数字/下划线且不超长。返回 null 表示通过 */
function validateMpProductId(value) {
  const v = String(value || '').trim()
  if (!v) return null
  if (v.length > MP_PRODUCT_ID_MAX) {
    return `道具ID最长 ${MP_PRODUCT_ID_MAX} 个字符，当前 ${v.length} 个`
  }
  if (!MP_PRODUCT_ID_RE.test(v)) {
    return '道具ID只能包含字母、数字、下划线（如 storage200）'
  }
  return null
}

const rules = {
  name: [{ required: true, message: '请输入套餐名称', trigger: 'blur' }],
  storageGb: [{ required: true, message: '请输入存储容量', trigger: 'blur' }],
  price: [{ required: true, message: '请输入售价', trigger: 'blur' }],
  durationType: [{ required: true, message: '请选择时长类型', trigger: 'change' }],
  mpProductId: [{
    validator: (rule, value, callback) => {
      const err = validateMpProductId(value)
      err ? callback(new Error(err)) : callback()
    },
    trigger: 'blur'
  }]
}

function resetForm() {
  form.id = null
  form.name = ''
  form.storageGb = 10
  form.price = 9.9
  form.originalPrice = null
  form.description = ''
  form.sortOrder = 0
  form.status = 1
  form.durationType = 2
  // 新增时道具ID 留空，不预设
  form.mpProductId = ''
}

async function loadData() {
  loading.value = true
  try {
    const result = await request({ url: '/admin/storage-package/list', method: 'get' })
    const res = result.data
    if (res.code === 200) {
      tableData.value = res.data || []
    }
  } catch (e) {
    console.error('加载失败:', e)
  } finally {
    loading.value = false
  }
}

async function loadQuotaConfig() {
  try {
    const result = await getSystemConfigByKey('default_storage_quota_gb')
    const res = result.data
    if (res.code === 200 && res.data !== null && res.data !== undefined) {
      defaultStorageQuotaGb.value = parseInt(res.data)
    }
  } catch (e) {
    console.error('加载配额配置失败:', e)
  }
}

async function handleSaveQuota() {
  quotaSaving.value = true
  try {
    await addSystemConfig([{
      configKey: 'default_storage_quota_gb',
      configValue: String(defaultStorageQuotaGb.value),
      name: '默认赠送空间(GB)',
      configDesc: '非会员和会员基础存储配额(GB)',
      groupData: 8
    }])
    ElMessage.success('保存成功')
  } catch (e) {
    console.error('保存失败:', e)
    ElMessage.error('保存失败')
  } finally {
    quotaSaving.value = false
  }
}

function handleAdd() {
  resetForm()
  dialogTitle.value = '添加套餐'
  dialogVisible.value = true
}

function handleEdit(row) {
  resetForm()
  form.id = row.id
  form.name = row.name
  form.storageGb = row.storageGb
  form.price = row.price
  form.originalPrice = row.originalPrice
  form.description = row.description
  form.sortOrder = row.sortOrder
  form.status = row.status
  form.durationType = row.durationType || 2
  // 道具ID 回填：后端 StoragePackageDTO.mpProductId，可能为 null（未绑定）
  form.mpProductId = row.mpProductId || ''
  dialogTitle.value = '编辑套餐'
  dialogVisible.value = true
}

async function handleSubmit() {
  if (formRef.value) {
    try {
      await formRef.value.validate()
    } catch (e) {
      return
    }
  }
  // 道具ID 兜底校验（表单规则已拦一次）
  const mpProductIdErr = validateMpProductId(form.mpProductId)
  if (mpProductIdErr) {
    ElMessage.warning(mpProductIdErr)
    return
  }
  submitting.value = true
  try {
    // 道具ID：去首尾空白后提交。这里**总是带该字段**（空串 = 清空），
    // 后端据此区分"不修改"（字段缺省）与"清空"（空串）。
    const data = { ...form, mpProductId: String(form.mpProductId || '').trim() }
    if (form.id) {
      const result = await request({ url: '/admin/storage-package', method: 'put', data })
      const res = result.data
      if (res.code === 200) ElMessage.success('编辑成功')
      else { ElMessage.error(res.message || '编辑失败'); return }
    } else {
      const result = await request({ url: '/admin/storage-package', method: 'post', data })
      const res = result.data
      if (res.code === 200) ElMessage.success('添加成功')
      else { ElMessage.error(res.message || '添加失败'); return }
    }
    dialogVisible.value = false
    loadData()
  } catch (e) {
    // 唯一索引冲突等：拦截器把后端可读提示包成 Error.message，必须显示出来
    ElMessage.error(e?.message || '操作失败')
  } finally {
    submitting.value = false
  }
}

async function handleToggleStatus(row) {
  try {
    const newStatus = row.status === 1 ? 0 : 1
    const result = await request({
      url: '/admin/storage-package',
      method: 'put',
      data: { id: row.id, status: newStatus }
    })
    const res = result.data
    if (res.code === 200) ElMessage.success(newStatus === 1 ? '已启用' : '已禁用')
    loadData()
  } catch (e) {
    ElMessage.error('操作失败')
  }
}

async function handleDelete(id) {
  try {
    const result = await request({ url: `/admin/storage-package/${id}`, method: 'delete' })
    const res = result.data
    if (res.code === 200) ElMessage.success('删除成功')
    loadData()
  } catch (e) {
    ElMessage.error('删除失败')
  }
}

onMounted(() => {
  loadData()
  loadQuotaConfig()
})
</script>

<style scoped>
.storage-package-container {
  padding: 20px;
}
.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.form-tip {
  font-size: 12px;
  color: #999;
  margin-top: 4px;
  line-height: 1.5;
}
/* 道具ID 展示 */
.prop-id-text {
  font-family: Consolas, Monaco, monospace;
  font-size: 13px;
  color: #303133;
}
</style>
