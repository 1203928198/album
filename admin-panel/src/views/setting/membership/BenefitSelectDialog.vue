<!--
 * 权益选择弹框组件
 * @author BlackJack
 * @date 2026-01-12
-->
<template>
  <el-dialog
      v-model="dialogVisible"
      title="选择套餐权益"
      width="900px"
      :close-on-click-modal="false"
      @open="handleOpen"
  >
    <div class="benefit-dialog-content">
      <!-- 左侧：权益选择列表 -->
      <div class="benefit-list-panel">
        <div class="panel-header">
          <span>权益列表</span>
        </div>
        <div class="benefit-list">
          <div
              v-for="benefit in benefitList"
              :key="benefit.id"
              class="benefit-item"
              :class="{ selected: isSelected(benefit.id), active: currentBenefit?.id === benefit.id }"
              @click="selectBenefit(benefit)"
          >
            <el-checkbox
                :model-value="isSelected(benefit.id)"
                @change="(val) => toggleBenefit(benefit, val)"
                @click.stop
            />
            <span class="benefit-name">{{ benefit.benefitName }}</span>
            <el-select
                v-if="isSelected(benefit.id)"
                v-model="getSelectedBenefit(benefit.id).benefitValue"
                placeholder="权益值"
                size="small"
                style="width: 100px; margin-left: auto;"
                clearable
                allow-create
                filterable
                @click.stop
            >
              <el-option label="100G" value="100G" />
              <el-option label="300G" value="300G" />
              <el-option label="500G" value="500G" />
              <el-option label="1T" value="1T" />
              <el-option label="无限" value="无限" />
            </el-select>
          </div>
          <div v-if="benefitList.length === 0" class="empty-tip">暂无权益定义</div>
        </div>
      </div>

      <!-- 右侧：权益管理 -->
      <div class="benefit-manage-panel">
        <div class="panel-header">
          <span>权益管理</span>
          <el-button type="primary" size="small" @click="handleAddBenefit">添加权益</el-button>
        </div>
        <div class="benefit-form-area">
          <el-form
              v-if="showForm"
              ref="benefitFormRef"
              :model="benefitForm"
              :rules="benefitFormRules"
              label-width="80px"
              size="small"
          >
            <el-form-item label="权益名称" prop="benefitName">
              <el-input v-model="benefitForm.benefitName" placeholder="请输入权益名称" />
            </el-form-item>
            <el-form-item label="权益描述" prop="benefitDesc">
              <el-input v-model="benefitForm.benefitDesc" type="textarea" :rows="2" placeholder="请输入权益描述" />
            </el-form-item>
            <el-form-item label="拦截页面" prop="pagePaths">
              <div class="page-pick-wrap">
                <el-checkbox-group v-model="checkedPresetPaths" class="page-check-group">
                  <el-checkbox
                      v-for="page in INTERCEPTABLE_PAGES"
                      :key="page.path"
                      :label="page.path"
                      class="page-checkbox"
                  >
                    {{ page.label }}
                  </el-checkbox>
                </el-checkbox-group>
                <div class="custom-path-row">
                  <el-input
                      v-model="customPathInput"
                      placeholder="其他页面路径，回车添加"
                      size="small"
                      style="flex: 1;"
                      @keyup.enter="addCustomPath"
                  />
                  <el-button size="small" @click="addCustomPath">添加</el-button>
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
              </div>
            </el-form-item>
            <el-form-item label="状态" prop="status">
              <el-radio-group v-model="benefitForm.status">
                <el-radio :label="1">启用</el-radio>
                <el-radio :label="0">禁用</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-collapse class="advanced-collapse">
              <el-collapse-item title="高级配置" name="advanced">
                <el-form-item label="权益图标" prop="benefitIcon">
                  <el-input v-model="benefitForm.benefitIcon" placeholder="请输入图标URL或图标名" />
                </el-form-item>
                <el-form-item label="API路径" prop="apiPaths">
                  <el-input v-model="apiPathsStr" type="textarea" :rows="2" placeholder="多个路径用逗号分隔，支持通配符*" />
                </el-form-item>
                <el-form-item label="排序" prop="sortOrder">
                  <el-input-number v-model="benefitForm.sortOrder" :min="0" />
                </el-form-item>
              </el-collapse-item>
            </el-collapse>
            <el-form-item>
              <el-button type="primary" @click="handleSaveBenefit" :loading="saveLoading">
                {{ isEditBenefit ? '更新权益' : '创建权益' }}
              </el-button>
              <el-button v-if="isEditBenefit" type="danger" @click="handleDeleteBenefit" :loading="deleteLoading">
                删除权益
              </el-button>
              <el-button @click="resetForm">取消</el-button>
            </el-form-item>
          </el-form>
          <div v-else class="form-placeholder">
            <p>点击左侧权益查看详情</p>
            <p>或点击「添加权益」创建新权益</p>
          </div>
        </div>
      </div>
    </div>

    <template #footer>
      <el-button @click="handleCancel">取消</el-button>
      <el-button type="primary" @click="handleConfirm">确认</el-button>
    </template>
  </el-dialog>
</template>


<script setup>
/**
 * 权益选择弹框组件脚本
 * @author BlackJack
 * @date 2026-01-12
 */
import { ref, reactive, computed, defineProps, defineEmits } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getBenefitList,
  createBenefit,
  updateBenefit,
  deleteBenefit,
  checkBenefitLinked
} from '@/api/index'
import { INTERCEPTABLE_PAGES, splitPresetAndCustom } from '../intercept-popup/presetPages'

const props = defineProps({
  visible: { type: Boolean, default: false },
  selectedBenefits: { type: Array, default: () => [] }
})

const emit = defineEmits(['update:visible', 'confirm'])

const dialogVisible = computed({
  get: () => props.visible,
  set: (val) => emit('update:visible', val)
})

// 权益列表
const benefitList = ref([])
// 已选权益（本地副本）
const localSelectedBenefits = ref([])
// 当前选中的权益（用于右侧表单）
const currentBenefit = ref(null)
// 是否显示表单
const showForm = ref(false)
// 是否编辑模式
const isEditBenefit = ref(false)
// 加载状态
const saveLoading = ref(false)
const deleteLoading = ref(false)

const benefitFormRef = ref(null)

// 权益表单
const defaultBenefitForm = {
  id: null,
  benefitName: '',
  benefitDesc: '',
  benefitIcon: '',
  pagePaths: [],
  apiPaths: [],
  sortOrder: 0,
  status: 1
}
const benefitForm = reactive({ ...defaultBenefitForm })

// 拦截页面：预设勾选 + 自定义路径（提交时合并进 pagePaths）
const checkedPresetPaths = ref([])
const customPaths = ref([])
const customPathInput = ref('')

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

const syncPagePickersFromForm = () => {
  const { presetPaths, customPaths: custom } = splitPresetAndCustom(benefitForm.pagePaths || [])
  checkedPresetPaths.value = presetPaths
  customPaths.value = custom
  customPathInput.value = ''
}

const resetPagePickers = () => {
  checkedPresetPaths.value = []
  customPaths.value = []
  customPathInput.value = ''
}

// 路径字符串（用于输入）
const apiPathsStr = computed({
  get: () => (benefitForm.apiPaths || []).join(','),
  set: (val) => { benefitForm.apiPaths = val ? val.split(',').map(s => s.trim()).filter(s => s) : [] }
})

// 表单校验规则
const benefitFormRules = {
  benefitName: [{ required: true, message: '请输入权益名称', trigger: 'blur' }]
}

/**
 * 弹框打开时初始化
 * @author BlackJack
 * @date 2026-01-12
 */
const handleOpen = async () => {
  localSelectedBenefits.value = JSON.parse(JSON.stringify(props.selectedBenefits || []))
  showForm.value = false
  currentBenefit.value = null
  await fetchBenefitList()
}

/**
 * 获取权益列表
 * @author BlackJack
 * @date 2026-01-12
 * @update BlackJack 2026-01-12 修复 axios 响应数据取值
 */
const fetchBenefitList = async () => {
  try {
    const res = await getBenefitList()
    const result = res.data // axios 响应的 data
    if (result.code === 200) {
      benefitList.value = result.data || []
    }
  } catch (error) {
    console.error('获取权益列表失败:', error)
  }
}

/**
 * 判断权益是否已选中
 * @author BlackJack
 * @date 2026-01-12
 */
const isSelected = (benefitId) => {
  return localSelectedBenefits.value.some(b => (b.benefitId || b.id) === benefitId)
}

/**
 * 获取已选权益对象
 * @author BlackJack
 * @date 2026-01-12
 */
const getSelectedBenefit = (benefitId) => {
  return localSelectedBenefits.value.find(b => (b.benefitId || b.id) === benefitId) || {}
}

/**
 * 切换权益选中状态
 * @author BlackJack
 * @date 2026-01-12
 */
const toggleBenefit = (benefit, checked) => {
  if (checked) {
    localSelectedBenefits.value.push({
      benefitId: benefit.id,
      benefitName: benefit.benefitName,
      isEnabled: 1,
      benefitValue: ''
    })
  } else {
    const index = localSelectedBenefits.value.findIndex(b => (b.benefitId || b.id) === benefit.id)
    if (index > -1) {
      localSelectedBenefits.value.splice(index, 1)
    }
  }
}

/**
 * 选中权益查看详情
 * @author BlackJack
 * @date 2026-01-12
 */
const selectBenefit = (benefit) => {
  currentBenefit.value = benefit
  isEditBenefit.value = true
  showForm.value = true
  Object.assign(benefitForm, {
    id: benefit.id,
    benefitName: benefit.benefitName,
    benefitDesc: benefit.benefitDesc || '',
    benefitIcon: benefit.benefitIcon || '',
    pagePaths: benefit.pagePaths || [],
    apiPaths: benefit.apiPaths || [],
    sortOrder: benefit.sortOrder || 0,
    status: benefit.status !== undefined ? benefit.status : 1
  })
  syncPagePickersFromForm()
}

/**
 * 添加新权益
 * @author BlackJack
 * @date 2026-01-12
 */
const handleAddBenefit = () => {
  currentBenefit.value = null
  isEditBenefit.value = false
  showForm.value = true
  Object.assign(benefitForm, { ...defaultBenefitForm })
  resetPagePickers()
}

/**
 * 重置表单
 * @author BlackJack
 * @date 2026-01-12
 */
const resetForm = () => {
  showForm.value = false
  currentBenefit.value = null
  Object.assign(benefitForm, { ...defaultBenefitForm })
  resetPagePickers()
}

/**
 * 保存权益
 * @author BlackJack
 * @date 2026-01-12
 * @update BlackJack 2026-01-12 修复 axios 响应数据取值
 */
const handleSaveBenefit = async () => {
  try {
    await benefitFormRef.value.validate()
    saveLoading.value = true
    
    const submitData = {
      benefitName: benefitForm.benefitName,
      benefitDesc: benefitForm.benefitDesc,
      benefitIcon: benefitForm.benefitIcon,
      pagePaths: [...checkedPresetPaths.value, ...customPaths.value],
      apiPaths: benefitForm.apiPaths,
      sortOrder: benefitForm.sortOrder,
      status: benefitForm.status
    }
    
    let res
    if (isEditBenefit.value) {
      res = await updateBenefit(benefitForm.id, submitData)
    } else {
      res = await createBenefit(submitData)
    }
    
    const result = res.data // axios 响应的 data
    if (result.code === 200) {
      ElMessage.success(isEditBenefit.value ? '更新成功' : '创建成功')
      await fetchBenefitList()
      if (!isEditBenefit.value) {
        resetForm()
      } else {
        const updated = benefitList.value.find(b => b.id === benefitForm.id)
        if (updated) {
          currentBenefit.value = updated
          const selectedIndex = localSelectedBenefits.value.findIndex(b => (b.benefitId || b.id) === benefitForm.id)
          if (selectedIndex > -1) {
            localSelectedBenefits.value[selectedIndex].benefitName = updated.benefitName
          }
        }
      }
    } else {
      ElMessage.error(result.msg || (isEditBenefit.value ? '更新失败' : '创建失败'))
    }
  } catch (error) {
    console.error('保存权益失败:', error)
  } finally {
    saveLoading.value = false
  }
}

/**
 * 删除权益
 * @author BlackJack
 * @date 2026-01-12
 * @update BlackJack 2026-01-12 修复 axios 响应数据取值
 */
const handleDeleteBenefit = async () => {
  try {
    const linkedRes = await checkBenefitLinked(benefitForm.id)
    const linkedResult = linkedRes.data
    if (linkedResult.code === 200 && linkedResult.data) {
      ElMessage.warning('该权益已被套餐关联，无法删除')
      return
    }
    
    await ElMessageBox.confirm('确定要删除该权益吗？', '提示', { type: 'warning' })
    deleteLoading.value = true
    
    const res = await deleteBenefit(benefitForm.id)
    const result = res.data
    if (result.code === 200) {
      ElMessage.success('删除成功')
      const index = localSelectedBenefits.value.findIndex(b => (b.benefitId || b.id) === benefitForm.id)
      if (index > -1) {
        localSelectedBenefits.value.splice(index, 1)
      }
      await fetchBenefitList()
      resetForm()
    } else {
      ElMessage.error(result.msg || '删除失败')
    }
  } catch (error) {
    if (error !== 'cancel') {
      console.error('删除权益失败:', error)
    }
  } finally {
    deleteLoading.value = false
  }
}

/**
 * 取消
 * @author BlackJack
 * @date 2026-01-12
 */
const handleCancel = () => {
  dialogVisible.value = false
}

/**
 * 确认选择
 * @author BlackJack
 * @date 2026-01-12
 */
const handleConfirm = () => {
  emit('confirm', localSelectedBenefits.value)
  dialogVisible.value = false
}
</script>

<style scoped>
.benefit-dialog-content {
  display: flex;
  gap: 20px;
  min-height: 400px;
}

.benefit-list-panel {
  flex: 1;
  border: 1px solid #e4e7ed;
  border-radius: 4px;
  display: flex;
  flex-direction: column;
}

.benefit-manage-panel {
  flex: 1;
  border: 1px solid #e4e7ed;
  border-radius: 4px;
  display: flex;
  flex-direction: column;
}

.panel-header {
  padding: 10px 15px;
  background: #f5f7fa;
  border-bottom: 1px solid #e4e7ed;
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-weight: bold;
}

.benefit-list {
  flex: 1;
  overflow-y: auto;
  padding: 10px;
}

.benefit-item {
  display: flex;
  align-items: center;
  padding: 10px;
  border: 1px solid #e4e7ed;
  border-radius: 4px;
  margin-bottom: 8px;
  cursor: pointer;
  transition: all 0.2s;
}

.benefit-item:hover {
  background: #f5f7fa;
}

.benefit-item.selected {
  border-color: #409eff;
  background: #ecf5ff;
}

.benefit-item.active {
  border-color: #67c23a;
}

.benefit-name {
  margin-left: 10px;
}

.benefit-form-area {
  flex: 1;
  padding: 15px;
  overflow-y: auto;
}

.form-placeholder {
  display: flex;
  flex-direction: column;
  justify-content: center;
  align-items: center;
  height: 100%;
  color: #909399;
}

.empty-tip {
  text-align: center;
  color: #909399;
  padding: 20px;
}

.page-pick-wrap {
  width: 100%;
}

.page-check-group {
  width: 100%;
  border: 1px solid #e4e7ed;
  border-radius: 4px;
  padding: 8px 10px 0;
  max-height: 180px;
  overflow-y: auto;
}

.page-checkbox {
  display: inline-flex;
  width: calc(50% - 10px);
  margin-right: 10px;
  margin-bottom: 8px;
}

.custom-path-row {
  display: flex;
  gap: 8px;
  width: 100%;
  margin-top: 8px;
}

.custom-path-tags {
  width: 100%;
  margin-top: 6px;
}

.advanced-collapse {
  width: 100%;
  margin-left: 20px;
  border-top: 1px dashed #e4e7ed;
}
</style>
