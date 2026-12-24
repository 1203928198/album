<!--
 * 会员拦截配置页面
 * 配置权益（= 拦截弹窗）与生效页面：用户进入勾选的页面操作时，
 * 小程序端 VipRelease 组件调 /membership/check-page 校验，非会员弹出开通弹窗。
 * 数据源：/admin/benefits CRUD（与「会员套餐-选择套餐权益」共用同一套权益定义）。
-->
<template>
  <div class="intercept-container">
    <div class="panel-toolbar">
      <el-button type="primary" @click="handleAdd">新增拦截弹窗</el-button>
      <el-button @click="fetchList">刷新</el-button>
      <span class="toolbar-tip">勾选页面后，非会员进入该页面操作将弹出会员开通弹窗；权益需挂到会员套餐后才对对应套餐生效。</span>
    </div>

    <el-table :data="benefitList" style="width: 100%" v-loading="loading">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="benefitName" label="权益名称" min-width="140" show-overflow-tooltip />
      <el-table-column prop="benefitDesc" label="弹窗提示文案" min-width="200" show-overflow-tooltip>
        <template #default="scope">
          <span v-if="scope.row.benefitDesc">{{ scope.row.benefitDesc }}</span>
          <span v-else style="color: #999;">-</span>
        </template>
      </el-table-column>
      <el-table-column label="拦截页面" min-width="280">
        <template #default="scope">
          <template v-if="(scope.row.pagePaths || []).length">
            <el-tag
                v-for="path in scope.row.pagePaths"
                :key="path"
                size="small"
                style="margin-right: 5px; margin-bottom: 5px;"
                :type="isPresetPath(path) ? 'primary' : 'info'"
            >
              {{ getPageLabel(path) }}
            </el-tag>
          </template>
          <span v-else style="color: #999;">未配置（不拦截）</span>
        </template>
      </el-table-column>
      <el-table-column prop="sortOrder" label="排序" width="80" />
      <el-table-column label="状态" width="90" align="center">
        <template #default="scope">
          <el-tag :type="scope.row.status === 1 ? 'success' : 'info'" size="small">
            {{ scope.row.status === 1 ? '拦截生效' : '已停用' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="scope">
          <el-button type="primary" link @click="handleEdit(scope.row)">编辑</el-button>
          <el-button type="danger" link @click="handleDelete(scope.row)">删除</el-button>
        </template>
      </el-table-column>
      <template #empty>
        <el-empty description="暂无拦截弹窗配置" :image-size="80" />
      </template>
    </el-table>

    <!-- 新增/编辑弹窗 -->
    <el-dialog
        v-model="dialogVisible"
        :title="isEdit ? '编辑拦截弹窗' : '新增拦截弹窗'"
        width="640px"
        :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="110px">
        <el-form-item label="权益名称" prop="benefitName">
          <el-input v-model="form.benefitName" placeholder="如：新建搬家、批量转存" maxlength="30" />
          <div class="form-tip">建议用功能名。小程序端弹窗按名称匹配对应的权益介绍文案。</div>
        </el-form-item>
        <el-form-item label="弹窗提示文案" prop="benefitDesc">
          <el-input
              v-model="form.benefitDesc"
              type="textarea"
              :rows="3"
              placeholder="展示在会员弹窗上的说明文字，如：开通会员即可使用搬家功能"
              maxlength="200"
              show-word-limit
          />
        </el-form-item>
        <el-form-item label="拦截页面" prop="pagePaths">
          <div class="page-check-group">
            <el-checkbox-group v-model="checkedPresetPaths">
              <el-checkbox
                  v-for="page in INTERCEPTABLE_PAGES"
                  :key="page.path"
                  :label="page.path"
                  class="page-checkbox"
              >
                {{ page.label }}
              </el-checkbox>
            </el-checkbox-group>
          </div>
          <div class="custom-path-row">
            <el-input
                v-model="customPathInput"
                placeholder="其他页面路径，如：subpages/shop/xxx/index"
                size="small"
                style="flex: 1;"
                @keyup.enter="addCustomPath"
            />
            <el-button size="small" type="primary" plain @click="addCustomPath">添加</el-button>
          </div>
          <div v-if="customPaths.length" class="custom-path-tags">
            <el-tag
                v-for="path in customPaths"
                :key="path"
                size="small"
                type="info"
                closable
                style="margin-right: 5px; margin-bottom: 5px;"
                @close="removeCustomPath(path)"
            >
              {{ path }}
            </el-tag>
          </div>
          <div class="form-tip">勾选后，非会员进入这些页面操作会弹出开通会员弹窗；自定义路径仅当小程序端该页面已接入拦截组件时才会生效。</div>
        </el-form-item>
        <el-form-item label="排序" prop="sortOrder">
          <el-input-number v-model="form.sortOrder" :min="0" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="form.status">
            <el-radio :label="1">拦截生效</el-radio>
            <el-radio :label="0">停用</el-radio>
          </el-radio-group>
          <div class="form-tip">停用后小程序端该页面不再弹出拦截弹窗，直接放行。</div>
        </el-form-item>

        <el-collapse class="advanced-collapse">
          <el-collapse-item title="高级配置" name="advanced">
            <el-form-item label="API路径" prop="apiPaths">
              <el-input
                  v-model="apiPathsStr"
                  type="textarea"
                  :rows="2"
                  placeholder="多个路径用逗号分隔，支持通配符 *（一般无需填写）"
              />
              <div class="form-tip">用于后端接口级权限校验，属高级能力，保持为空即可。</div>
            </el-form-item>
            <el-form-item label="权益图标" prop="benefitIcon">
              <el-input v-model="form.benefitIcon" placeholder="图标URL或图标名（一般无需填写）" />
            </el-form-item>
          </el-collapse-item>
        </el-collapse>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitLoading" @click="handleSubmit">{{ isEdit ? '保存修改' : '创建' }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getBenefitList,
  createBenefit,
  updateBenefit,
  deleteBenefit,
  checkBenefitLinked
} from '@/api/index'
import { INTERCEPTABLE_PAGES, splitPresetAndCustom } from './presetPages'

const loading = ref(false)
const benefitList = ref([])

const dialogVisible = ref(false)
const isEdit = ref(false)
const submitLoading = ref(false)
const formRef = ref(null)

const defaultForm = {
  id: null,
  benefitName: '',
  benefitDesc: '',
  benefitIcon: '',
  pagePaths: [],
  apiPaths: [],
  sortOrder: 0,
  status: 1
}
const form = reactive({ ...defaultForm })

// 拦截页面：预设勾选 + 自定义路径
const checkedPresetPaths = ref([])
const customPaths = ref([])
const customPathInput = ref('')

const apiPathsStr = computed({
  get: () => (form.apiPaths || []).join(','),
  set: (val) => { form.apiPaths = val ? val.split(',').map(s => s.trim()).filter(s => s) : [] }
})

const formRules = {
  benefitName: [{ required: true, message: '请输入权益名称', trigger: 'blur' }]
}

const isPresetPath = (path) => INTERCEPTABLE_PAGES.some((page) => page.path === path)
const getPageLabel = (path) => {
  const preset = INTERCEPTABLE_PAGES.find((page) => page.path === path)
  return preset ? preset.label : path
}

const addCustomPath = () => {
  const path = (customPathInput.value || '').trim().replace(/^\//, '')
  if (!path) return
  if (checkedPresetPaths.value.includes(path) || customPaths.value.includes(path)) {
    ElMessage.warning('该路径已添加')
    return
  }
  customPaths.value.push(path)
  customPathInput.value = ''
}

const removeCustomPath = (path) => {
  customPaths.value = customPaths.value.filter((item) => item !== path)
}

const fetchList = async () => {
  loading.value = true
  try {
    const res = await getBenefitList()
    const result = res.data
    if (result.code === 200) {
      benefitList.value = result.data || []
    } else {
      ElMessage.error(result.msg || '获取拦截配置失败')
    }
  } catch (error) {
    console.error('获取拦截配置失败:', error)
  } finally {
    loading.value = false
  }
}

const handleAdd = () => {
  isEdit.value = false
  Object.assign(form, { ...defaultForm })
  checkedPresetPaths.value = []
  customPaths.value = []
  customPathInput.value = ''
  dialogVisible.value = true
}

const handleEdit = (row) => {
  isEdit.value = true
  const pagePaths = row.pagePaths || []
  const { presetPaths, customPaths: custom } = splitPresetAndCustom(pagePaths)
  Object.assign(form, {
    id: row.id,
    benefitName: row.benefitName || '',
    benefitDesc: row.benefitDesc || '',
    benefitIcon: row.benefitIcon || '',
    pagePaths,
    apiPaths: row.apiPaths || [],
    sortOrder: row.sortOrder || 0,
    status: row.status !== undefined ? row.status : 1
  })
  checkedPresetPaths.value = presetPaths
  customPaths.value = custom
  customPathInput.value = ''
  dialogVisible.value = true
}

const handleSubmit = async () => {
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  submitLoading.value = true
  try {
    const submitData = {
      benefitName: form.benefitName.trim(),
      benefitDesc: form.benefitDesc,
      benefitIcon: form.benefitIcon,
      pagePaths: [...checkedPresetPaths.value, ...customPaths.value],
      apiPaths: form.apiPaths,
      sortOrder: form.sortOrder,
      status: form.status
    }
    const res = isEdit.value ? await updateBenefit(form.id, submitData) : await createBenefit(submitData)
    const result = res.data
    if (result.code === 200) {
      ElMessage.success(isEdit.value ? '保存成功' : '创建成功')
      dialogVisible.value = false
      await fetchList()
    } else {
      ElMessage.error(result.msg || (isEdit.value ? '保存失败' : '创建失败'))
    }
  } catch (error) {
    console.error('保存拦截配置失败:', error)
  } finally {
    submitLoading.value = false
  }
}

const handleDelete = async (row) => {
  try {
    const linkedRes = await checkBenefitLinked(row.id)
    const linkedResult = linkedRes.data
    if (linkedResult.code === 200 && linkedResult.data) {
      ElMessage.warning('该权益已被会员套餐关联，请先在「会员套餐」中取消关联后再删除')
      return
    }
    await ElMessageBox.confirm(
      `确定删除拦截弹窗「${row.benefitName}」吗？删除后相关页面将不再拦截。`,
      '提示',
      { type: 'warning' }
    )
    const res = await deleteBenefit(row.id)
    const result = res.data
    if (result.code === 200) {
      ElMessage.success('删除成功')
      await fetchList()
    } else {
      ElMessage.error(result.msg || '删除失败')
    }
  } catch (error) {
    if (error !== 'cancel') {
      console.error('删除拦截配置失败:', error)
    }
  }
}

onMounted(() => {
  fetchList()
})
</script>

<style scoped>
.intercept-container {
  width: 100%;
}

.panel-toolbar {
  display: flex;
  align-items: center;
  margin-bottom: 15px;
}

.toolbar-tip {
  margin-left: 15px;
  color: #909399;
  font-size: 12px;
}

.form-tip {
  color: #999;
  font-size: 12px;
  line-height: 1.5;
  margin-top: 4px;
  width: 100%;
}

.page-check-group {
  width: 100%;
  border: 1px solid #e4e7ed;
  border-radius: 4px;
  padding: 10px 12px 0;
  max-height: 220px;
  overflow-y: auto;
}

.page-checkbox {
  display: inline-flex;
  width: calc(50% - 10px);
  margin-right: 10px;
  margin-bottom: 10px;
}

.custom-path-row {
  display: flex;
  gap: 8px;
  width: 100%;
  margin-top: 10px;
}

.custom-path-tags {
  width: 100%;
  margin-top: 8px;
}

.advanced-collapse {
  width: 100%;
  margin-left: 30px;
  border-top: 1px dashed #e4e7ed;
}
</style>
