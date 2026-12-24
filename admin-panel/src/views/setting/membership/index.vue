<!--
 * 会员套餐管理页面
 * @author BlackJack
 * @date 2026-01-12
 * @update BlackJack 2026-01-12 增加空间大小、时长类型、权益配置功能
 * @update BlackJack 2026-01-15 增加等级列行内编辑功能
-->
<template>
  <div class="membership-container">
    <el-card class="membership-card">
      <template #header>
        <div class="card-header">
          <span>会员套餐设置</span>
          <el-button @click="refreshList" style="margin-left: 10px;">刷新</el-button>
          <el-button type="primary" size="small" @click="handleAddMembership">添加套餐</el-button>
        </div>
      </template>

      <el-table :data="membershipList" border style="width: 100%">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column label="图标" width="80">
          <template #default="scope">
            <el-image
                v-if="scope.row.iconUrl"
                :src="scope.row.iconUrl"
                style="width: 40px; height: 40px;"
                fit="contain"
                :preview-src-list="[scope.row.iconUrl]"
            />
            <span v-else style="color: #999;">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="packageName" label="套餐名称" min-width="120" />
        <!--
          道具ID（微信虚拟支付道具ID）= admin_package.mp_product_id。
          后端 AdminPackageController 的列表/详情会返回 mpProductId（DTO 字段），
          下单时由服务端作为 requestVirtualPayment 的 productId 传给微信。
          这里的值完全由甲方自己填：不预设、不自动生成；未填显示"未绑定"。
        -->
        <el-table-column label="道具ID" min-width="120">
          <template #default="scope">
            <span v-if="scope.row.mpProductId" class="prop-id-text">{{ scope.row.mpProductId }}</span>
            <el-tag v-else type="info" size="small">未绑定</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="price" label="价格" width="100">
          <template #default="scope">
            ¥{{ scope.row.price ? scope.row.price.toFixed(2) : '0.00' }}
          </template>
        </el-table-column>
        <el-table-column prop="validDays" label="有效期" width="100">
          <template #default="scope">
            {{ scope.row.validDays }} 天
          </template>
        </el-table-column>
        <el-table-column prop="storageSize" label="空间大小" width="100">
          <template #default="scope">
            {{ scope.row.storageSize || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="benefits" label="权益" min-width="200">
          <template #default="scope">
            <el-tag
                v-for="(benefit, index) in (scope.row.benefits || [])"
                :key="index"
                size="small"
                type="success"
                style="margin-right: 5px; margin-bottom: 5px;"
            >
              {{ benefit.benefitName }}
              <span v-if="benefit.benefitValue">({{ benefit.benefitValue }})</span>
            </el-tag>
            <span v-if="!scope.row.benefits || scope.row.benefits.length === 0" style="color: #999;">
              暂无权益
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="scope">
            <el-tag :type="scope.row.status === 1 ? 'success' : 'info'">
              {{ scope.row.status === 1 ? '启用' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="level" label="等级" width="140">
          <template #header>
            <span>等级</span>
            <el-tooltip content="等级数字越大表示套餐等级越高，等级值不可重复" placement="top">
              <el-icon style="margin-left: 4px; cursor: help;"><QuestionFilled /></el-icon>
            </el-tooltip>
          </template>
          <template #default="scope">
            <el-input-number
                v-model="scope.row.level"
                :min="1"
                :max="999"
                size="small"
                controls-position="right"
                style="width: 100px;"
                @blur="() => handleLevelBlur(scope.row)"
            />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="220" fixed="right">
          <template #default="scope">
            <el-button size="small" type="primary" @click="handleEdit(scope.row)">编辑</el-button>
            <el-button
                size="small"
                :type="scope.row.status === 1 ? 'warning' : 'success'"
                @click="handleToggleStatus(scope.row)"
            >
              {{ scope.row.status === 1 ? '禁用' : '启用' }}
            </el-button>
            <el-button size="small" type="danger" @click="handleDelete(scope.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-container">
        <el-pagination
            background
            layout="total, sizes, prev, pager, next, jumper"
            :total="total"
            :page-size="pageSize"
            :current-page="currentPage"
            @size-change="handleSizeChange"
            @current-change="handleCurrentChange"
        />
      </div>
    </el-card>

    <!-- 套餐编辑弹框 -->
    <el-dialog
        v-model="dialogVisible"
        :title="isEdit ? '编辑会员套餐' : '添加会员套餐'"
        width="600px"
        :close-on-click-modal="false"
    >
      <el-form ref="formRef" :model="membershipForm" :rules="formRules" label-width="100px">
        <el-form-item label="套餐名称" prop="packageName">
          <el-input v-model="membershipForm.packageName" placeholder="请输入套餐名称" />
        </el-form-item>
        <!--
          微信虚拟支付道具ID：由甲方自己填写（不预设、不自动生成），可留空、可清空。
          填之前需要先在微信虚拟支付后台「道具管理」把道具建好，这里填该道具的道具ID
          （字符串，如 yxc / scb / qyb 等）。留空保存 = 未绑定（库里存 NULL）。
        -->
        <el-form-item label="道具ID" prop="mpProductId">
          <el-input
              v-model="membershipForm.mpProductId"
              placeholder="可留空。填微信虚拟支付后台「道具管理」里的道具ID（字符串）"
              maxlength="20"
              clearable
          />
          <div class="form-tip">
            只允许字母/数字/下划线，最长 20 个字符；留空 = 未绑定，不填不影响其它功能。同一道具ID不能给两个套餐用。
          </div>
        </el-form-item>
        <el-form-item label="套餐图标">
          <div class="icon-upload-container">
            <el-upload
                class="icon-uploader"
                :show-file-list="false"
                :http-request="customIconUpload"
                accept="image/*"
            >
              <el-image
                  v-if="membershipForm.iconUrl"
                  :src="membershipForm.iconUrl"
                  style="width: 80px; height: 80px;"
                  fit="contain"
              />
              <el-icon v-else class="icon-uploader-icon"><Plus /></el-icon>
            </el-upload>
            <el-button v-if="membershipForm.iconDocId" type="danger" size="small" @click="removeIcon" style="margin-left: 10px;">删除图标</el-button>
          </div>
          <div style="color: #999; font-size: 12px; margin-top: 4px;">建议尺寸 128x128，支持 png/jpg</div>
        </el-form-item>
        <el-form-item label="套餐价格" prop="price">
          <el-input-number v-model="membershipForm.price" @change="getestimatedrebate" :min="0" :precision="2" />
          <span style="margin-left: 10px;">元</span>
        </el-form-item>
        <el-form-item label="原价" prop="originalPrice">
          <el-input-number v-model="membershipForm.originalPrice" :min="0" :precision="2" />
          <span style="margin-left: 10px;">元（划线价，不填则不显示）</span>
        </el-form-item>
        <el-form-item label="时长类型" prop="durationType">
          <el-select v-model="membershipForm.durationType" placeholder="请选择时长类型" style="width: 150px;">
            <el-option label="周" :value="1" />
            <el-option label="月" :value="2" />
            <el-option label="季" :value="3" />
            <el-option label="半年" :value="4" />
            <el-option label="年" :value="5" />
            <el-option label="2年" :value="6" />
            <el-option label="3年" :value="7" />
          </el-select>
        </el-form-item>
        <el-form-item label="有效期" prop="validDays">
          <el-input-number v-model="membershipForm.validDays" :min="1" disabled />
          <span style="margin-left: 10px;">天</span>
        </el-form-item>
        <el-form-item label="空间大小" prop="storageSize">
          <view style="margin-right: 10px;">
            <!-- <el-select v-model="membershipForm.storageSize" placeholder="请选择空间大小" clearable>
              <el-option label="100G" value="100G" />
              <el-option label="300G" value="300G" />
              <el-option label="500G" value="500G" />
              <el-option label="1T" value="1T" />
              <el-option label="无限" value="无限" />
            </el-select> -->
              <el-input-number v-model="membershipForm.storageSize"  />
          </view>
           <view style="width: 60px;">
            <el-select v-model="membershipForm.unit" placeholder="单位" clearable>
              <el-option label="G" value="G" />
              <el-option label="T" value="T" />
            </el-select>
          </view>
        </el-form-item>
        
      <el-form-item label="返佣比例" prop="rebateRatio">
          <el-input-number v-model="membershipForm.rebate_ratio" :min="0" :max="100" :precision="2" @change="getestimatedrebate" />
          <span style="margin-left: 10px;">%</span>
          <span style="margin-left: 15px; color: #f56c6c; font-weight: bold;">预计返佣金额：¥{{ estimated_rebate.toFixed(2) }}</span>
        </el-form-item>


        <el-form-item label="套餐描述" prop="description">
          <el-input v-model="membershipForm.description" type="textarea" :rows="3" placeholder="请输入套餐描述" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="membershipForm.status">
            <el-radio :label="1">启用</el-radio>
            <el-radio :label="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="套餐权益">
          <div class="benefit-tags">
            <el-tag
                v-for="(benefit, index) in membershipForm.benefits"
                :key="index"
                size="small"
                type="success"
                style="margin-right: 5px; margin-bottom: 5px;"
            >
              {{ benefit.benefitName }}
              <span v-if="benefit.benefitValue">({{ benefit.benefitValue }})</span>
            </el-tag>
            <span v-if="!membershipForm.benefits || membershipForm.benefits.length === 0" style="color: #999; margin-right: 10px;">
              暂无权益
            </span>
          </div>
          <el-button type="primary" size="small" @click="openBenefitDialog">选择套餐权益</el-button>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSubmit" :loading="submitLoading">确认</el-button>
      </template>
    </el-dialog>

    <!-- 权益选择弹框 -->
    <BenefitSelectDialog
        v-model:visible="benefitDialogVisible"
        :selected-benefits="membershipForm.benefits"
        @confirm="handleBenefitConfirm"
    />
  </div>
</template>


<script setup>
/**
 * 会员套餐管理页面脚本
 * @author BlackJack
 * @date 2026-01-12
 * @update BlackJack 2026-01-12 增加空间大小、时长类型、权益配置功能
 * @update BlackJack 2026-01-15 增加等级列行内编辑功能
 */
import { ref, reactive, onMounted, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { QuestionFilled, Plus } from '@element-plus/icons-vue'
import {
  getMembershipList,
  createPackageWithBenefits,
  updatePackageWithBenefits,
  deleteMembership,
  updateMembershipStatus,
  getPackageWithBenefits,
  updatePackageLevel,
  upLoadImg
} from '@/api/index'
import BenefitSelectDialog from './BenefitSelectDialog.vue'

// 列表数据
const membershipList = ref([])
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(10)

// 弹框控制
const dialogVisible = ref(false)
const benefitDialogVisible = ref(false)
const isEdit = ref(false)
const submitLoading = ref(false)
const formRef = ref(null)

// 表单数据
// 时长类型与天数映射
const durationTypeMap = {
  1: 7,    // 周
  2: 30,   // 月
  3: 90,   // 季
  4: 180,  // 半年
  5: 365,  // 年
  6: 730,  // 2年
  7: 1095  // 3年
}

const estimated_rebate = ref(0);

const defaultForm = {
  id: null,
  packageName: '',
  price: 0,
  originalPrice: 0,
  validDays: 30,
  storageSize: '',
  durationType: 2,
  description: '',
  status: 1,
  unit:'G',
  rebate_ratio:0,
  iconDocId: null,
  iconUrl: '',
  benefits: [],
  // 微信虚拟支付道具ID：默认空（不预设、不自动生成），甲方自己填
  mpProductId: ''
}
const membershipForm = reactive({ ...defaultForm })

// 道具ID 规则（与后端 AdminPackageDTO 的 @Size/@Pattern 一致；DB 列为 varchar(20)）
const MP_PRODUCT_ID_MAX = 20
const MP_PRODUCT_ID_RE = /^[A-Za-z0-9_]+$/

/**
 * 校验道具ID：可留空；填了则只允许字母/数字/下划线且不超长。
 * 返回 null 表示通过，否则返回错误提示。
 */
const validateMpProductId = (value) => {
  const v = String(value || '').trim()
  if (!v) return null
  if (v.length > MP_PRODUCT_ID_MAX) {
    return `道具ID最长 ${MP_PRODUCT_ID_MAX} 个字符，当前 ${v.length} 个`
  }
  if (!MP_PRODUCT_ID_RE.test(v)) {
    return '道具ID只能包含字母、数字、下划线（如 yxc、scb、qyb）'
  }
  return null
}

// 表单校验规则
const formRules = {
  packageName: [{ required: true, message: '请输入套餐名称', trigger: 'blur' }],
  price: [{ required: true, message: '请输入套餐价格', trigger: 'blur' }],
  mpProductId: [{
    validator: (rule, value, callback) => {
      const err = validateMpProductId(value)
      err ? callback(new Error(err)) : callback()
    },
    trigger: 'blur'
  }]
}

/**
 * 获取套餐列表
 * @author BlackJack
 * @date 2026-01-12
 */
/**
 * @update BlackJack 2026-01-12 修复数据字段取值，使用 items 字段；修复 total 类型
 * @update BlackJack 2026-01-15 保存原始等级值用于行内编辑回滚
 */
const fetchList = async () => {
  try {
    const res = await getMembershipList({ page: currentPage.value, pageSize: pageSize.value })
    const result = res.data // axios 响应的 data
    if (result.code === 200) {
      membershipList.value = result.data?.items || result.data?.records || result.data || []
      total.value = Number(result.data?.total) || membershipList.value.length
      // 保存原始等级值
      membershipList.value.forEach(item => {
        originalLevelMap.value[item.id] = item.level
      })
    }
  } catch (error) {
    console.error('获取套餐列表失败:', error)
  }
}

/**
 * 刷新列表
 * @author BlackJack
 * @date 2026-01-12
 */
const refreshList = () => {
  fetchList()
}

/**
 * 计算预计返佣金额
 */

 const getestimatedrebate=()=>{
    if(membershipForm.price==0 || membershipForm.rebate_ratio==0){
        estimated_rebate.value=0;
    }else{
      // 四舍五入保留2位小数，避免浮点精度问题
      estimated_rebate.value=Math.round(membershipForm.price*(membershipForm.rebate_ratio/100)*100)/100;
    }
 }

/**
 * 添加套餐
 * @author BlackJack
 * @date 2026-01-12
 */
const handleAddMembership = () => {
  isEdit.value = false
  Object.assign(membershipForm, { ...defaultForm, benefits: [] })
  estimated_rebate.value = 0
  dialogVisible.value = true
}

/**
 * 编辑套餐
 * @author BlackJack
 * @date 2026-01-12
 */
const handleEdit = async (row) => {
  isEdit.value = true
  try {
    const res = await getPackageWithBenefits(row.id)
    // 【响应层级修复】getPackageWithBenefits → GET /admin/package/detail/{id}（api/index.js:2032 直接 return request(...)），
    // utils/request.js:91 返回完整 axios response，业务码在 res.data.code；
    // 后端 AdminPackageController.getPackageDetail → Result<AdminPackageDTO>（AdminPackageController.java:63-73），
    // 套餐详情在 res.data.data（原先错读 res.data，拿到的是整个 Result，字段全 undefined，恒走 else 用 row 兜底）。
    if (res.data && res.data.code === 200) {
      const data = res.data.data
      Object.assign(membershipForm, {
        id: data.id,
        packageName: data.packageName,
        price: data.price,
        originalPrice: data.originalPrice || 0,
        validDays: data.validDays,
        storageSize: data.storageSize || '',
        durationType: data.durationType || 2,
        description: data.description || '',
        status: data.status,
        unit: data.unit || 'G',
        rebate_ratio: data.rebateRatio || 0,
        iconDocId: data.iconDocId || null,
        iconUrl: data.iconUrl || '',
        benefits: data.benefits || [],
        // 道具ID 回填：后端 AdminPackageDTO.mpProductId，可能为 null（未绑定）
        mpProductId: data.mpProductId || ''
      })
      // 计算预计返佣金额
      getestimatedrebate()
    } else {
      Object.assign(membershipForm, {
        id: row.id,
        packageName: row.packageName,
        price: row.price,
        originalPrice: row.originalPrice || 0,
        validDays: row.validDays,
        storageSize: row.storageSize || '',
        durationType: row.durationType || 2,
        description: row.description || '',
        status: row.status,
        unit: row.unit || 'G',
        rebate_ratio: row.rebateRatio || 0,
        iconDocId: row.iconDocId || null,
        iconUrl: row.iconUrl || '',
        benefits: row.benefits || [],
        mpProductId: row.mpProductId || ''
      })
      getestimatedrebate()
    }
  } catch (error) {
    Object.assign(membershipForm, {
      id: row.id,
      packageName: row.packageName,
      price: row.price,
      validDays: row.validDays,
      storageSize: row.storageSize || '',
      durationType: row.durationType || 2,
      description: row.description || '',
      status: row.status,
      unit: row.unit || 'G',
      rebate_ratio: row.rebateRatio || 0,
      iconDocId: row.iconDocId || null,
      iconUrl: row.iconUrl || '',
      benefits: row.benefits || []
    })
    getestimatedrebate()
  }
  dialogVisible.value = true
}

/**
 * 切换套餐状态
 * @author BlackJack
 * @date 2026-01-12
 */
const handleToggleStatus = async (row) => {
  const newStatus = row.status === 1 ? 0 : 1
  const statusText = newStatus === 1 ? '启用' : '禁用'
  try {
    await ElMessageBox.confirm(`确定要${statusText}该套餐吗？`, '提示', { type: 'warning' })
    const result = await updateMembershipStatus(row.id, newStatus)
    const res = result.data
    if (res.code === 200) {
      ElMessage.success(`${statusText}成功`)
      fetchList()
    } else {
      ElMessage.error(res.msg || `${statusText}失败`)
    }
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error(`${statusText}失败`)
    }
  }
}

/**
 * 删除套餐
 * @author BlackJack
 * @date 2026-01-12
 */
const handleDelete = async (row) => {
  try {
    await ElMessageBox.confirm('确定要删除该套餐吗？', '提示', { type: 'warning' })
    const result = await deleteMembership(row.id)
    const res = result.data
    if (res.code === 200) {
      ElMessage.success('删除成功')
      fetchList()
    } else {
      ElMessage.error(res.msg || '删除失败')
    }
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('删除失败')
    }
  }
}

// 保存原始等级值用于回滚
const originalLevelMap = ref({})

/**
 * 处理等级输入框失去焦点
 * 在失去焦点时检查值是否变化，如果变化则保存
 * @param {object} row 当前行数据
 * @author BlackJack
 * @date 2026-01-15
 */
const handleLevelBlur = async (row) => {
  const newLevel = row.level
  const originalLevel = originalLevelMap.value[row.id]

  // 如果值没有变化，不做处理
  if (newLevel === originalLevel) {
    return
  }

  // 校验等级值
  if (!newLevel || newLevel < 1) {
    ElMessage.warning('等级值必须为正整数')
    row.level = originalLevel
    return
  }

  try {
    const result = await updatePackageLevel(row.id, newLevel)
    const res = result.data
    if (res.code === 200) {
      ElMessage.success('等级更新成功')
      // 更新原始值
      originalLevelMap.value[row.id] = newLevel
    } else {
      ElMessage.error(res.msg || '等级更新失败')
      // 回滚到原始值
      row.level = originalLevel
    }
  } catch (error) {
    console.error('更新等级失败:', error)
    ElMessage.error('等级更新失败，可能与其他套餐等级重复')
    // 回滚到原始值
    row.level = originalLevel
  }
}

/**
 * 处理等级变化（保留用于兼容）
 * @param {object} row 当前行数据
 * @param {number} newLevel 新等级值
 * @author BlackJack
 * @date 2026-01-15
 */
const handleLevelChange = async (row, newLevel) => {
  // 保存原始值用于回滚
  if (originalLevelMap.value[row.id] === undefined) {
    originalLevelMap.value[row.id] = row.level
  }
  const originalLevel = originalLevelMap.value[row.id]
  
  // 如果值没有变化，不做处理
  if (newLevel === originalLevel) {
    return
  }
  
  // 校验等级值
  if (!newLevel || newLevel < 1) {
    ElMessage.warning('等级值必须为正整数')
    row.level = originalLevel
    return
  }
  
  try {
    const result = await updatePackageLevel(row.id, newLevel)
    const res = result.data
    if (res.code === 200) {
      ElMessage.success('等级更新成功')
      // 更新原始值
      originalLevelMap.value[row.id] = newLevel
    } else {
      ElMessage.error(res.msg || '等级更新失败')
      // 回滚到原始值
      row.level = originalLevel
    }
  } catch (error) {
    console.error('更新等级失败:', error)
    ElMessage.error('等级更新失败，可能与其他套餐等级重复')
    // 回滚到原始值
    row.level = originalLevel
  }
}

/**
 * 打开权益选择弹框
 * @author BlackJack
 * @date 2026-01-12
 */
const openBenefitDialog = () => {
  benefitDialogVisible.value = true
}

/**
 * 权益选择确认回调
 * @author BlackJack
 * @date 2026-01-12
 */
const handleBenefitConfirm = (benefits) => {
  membershipForm.benefits = benefits
}

/**
 * 自定义图标上传
 */
const customIconUpload = async (options) => {
  const formData = new FormData()
  formData.append('file', options.file)
  formData.append('path', '/images/')
  formData.append('fileType', 'images/icon')

  try {
    const response = await upLoadImg(formData)
    if (response.data && response.data.code === 200) {
      const data = response.data.data
      membershipForm.iconDocId = data.docId
      membershipForm.iconUrl = data.fileUrl || data.url || ''
      ElMessage.success('图标上传成功')
    } else {
      ElMessage.error(response.data?.msg || '图标上传失败')
    }
  } catch (error) {
    console.error('图标上传失败:', error)
    ElMessage.error('图标上传失败')
  }
}

/**
 * 删除图标
 */
const removeIcon = () => {
  membershipForm.iconDocId = null
  membershipForm.iconUrl = ''
}

/**
 * 提交表单
 * @author BlackJack
 * @date 2026-01-12
 */
const handleSubmit = async () => {
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  // 道具ID 兜底校验（表单规则已拦一次；这里再拦一次，避免只改别的字段时漏过）
  const mpProductIdErr = validateMpProductId(membershipForm.mpProductId)
  if (mpProductIdErr) {
    ElMessage.warning(mpProductIdErr)
    return
  }
  submitLoading.value = true
  try {
    // 归一化：去首尾空白；留空就传空串（后端把空串按"清空 = NULL"处理）
    const mpProductId = String(membershipForm.mpProductId || '').trim()

    const submitData = {
      id: membershipForm.id,
      packageName: membershipForm.packageName,
      price: membershipForm.price,
      originalPrice: membershipForm.originalPrice,
      validDays: membershipForm.validDays,
      storageSize: membershipForm.storageSize,
      durationType: membershipForm.durationType,
      description: membershipForm.description,
      status: membershipForm.status,
      unit:membershipForm.unit,
      rebateRatio:membershipForm.rebate_ratio,
      estimatedRebate:estimated_rebate.value,
      iconDocId: membershipForm.iconDocId,
      mpProductId: mpProductId,
      benefits: membershipForm.benefits.map(b => ({
        benefitId: b.benefitId || b.id,
        isEnabled: b.isEnabled !== undefined ? b.isEnabled : 1,
        benefitValue: b.benefitValue || ''
      }))
    }
    
    let result
    if (isEdit.value) {
      result = await updatePackageWithBenefits(submitData)
    } else {
      result = await createPackageWithBenefits(submitData)
    }
    let res = result.data
    console.log("更新弹框", res)
    if (res.code === 200) {
      ElMessage.success(isEdit.value ? '更新成功' : '创建成功')
      dialogVisible.value = false
      fetchList()
    } else {
      // 后端把业务失败包在 200 里时走这里（message 为可读提示，如道具ID重复占用）
      ElMessage.error(res.message || res.msg || (isEdit.value ? '更新失败' : '创建失败'))
      return
    }
  } catch (error) {
    // 唯一索引冲突等异常：响应拦截器 reject(new Error(后端 message))，必须显示出来，
    // 否则甲方只会看到"没反应"，不知道道具ID 被别的套餐占用了。
    console.error('提交失败:', error)
    ElMessage.error(error?.message || (isEdit.value ? '更新失败' : '创建失败'))
  } finally {
    submitLoading.value = false
  }
}

/**
 * 分页大小变化
 * @author BlackJack
 * @date 2026-01-12
 */
const handleSizeChange = (size) => {
  pageSize.value = size
  fetchList()
}

/**
 * 页码变化
 * @author BlackJack
 * @date 2026-01-12
 */
const handleCurrentChange = (page) => {
  currentPage.value = page
  fetchList()
}

/**
 * 监听时长类型变化，自动设置有效期天数
 * @author BlackJack
 * @date 2026-01-12
 */
watch(() => membershipForm.durationType, (newVal) => {
  if (newVal && durationTypeMap[newVal]) {
    membershipForm.validDays = durationTypeMap[newVal]
  }
})

onMounted(() => {
  fetchList()
})
</script>

<style scoped>
.membership-container {
  padding: 20px;
}

.membership-card {
  margin-bottom: 20px;
}

.card-header {
  display: flex;
  align-items: center;
}

.card-header span {
  font-size: 16px;
  font-weight: bold;
}

.pagination-container {
  margin-top: 20px;
  display: flex;
  justify-content: flex-end;
}

.benefit-tags {
  display: inline-block;
  margin-right: 10px;
}

.icon-upload-container {
  display: flex;
  align-items: center;
}

.icon-uploader {
  width: 80px;
  height: 80px;
  border: 1px dashed #d9d9d9;
  border-radius: 6px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
}

.icon-uploader:hover {
  border-color: #409eff;
}

.icon-uploader-icon {
  font-size: 28px;
  color: #8c939d;
}

/* 道具ID 展示与输入提示 */
.prop-id-text {
  font-family: Consolas, Monaco, monospace;
  font-size: 13px;
  color: #303133;
}

.form-tip {
  font-size: 12px;
  color: #999;
  line-height: 1.5;
  margin-top: 4px;
}
</style>
