<template>
  <div class="sync-boost">
    <el-card shadow="never">
      <div class="boost-toolbar">
        <el-button type="primary" @click="openPackageDialog()">新增套餐</el-button>
        <span class="boost-tip">购买加速后该商家商品向量同步任务优先处理（同步到搜图队列）</span>
      </div>

      <el-tabs v-model="activePanel">
        <el-tab-pane label="加速套餐" name="packages">
          <el-table :data="packages" border v-loading="packagesLoading">
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column prop="name" label="套餐名称" min-width="140" />
            <el-table-column label="价格" width="110">
              <template #default="{ row }">{{ formatPrice(row.priceCent) }}</template>
            </el-table-column>
            <el-table-column prop="days" label="时长(天)" width="90" />
            <el-table-column label="加速级别" width="100">
              <template #default="{ row }">
                <el-tag :type="levelType(row.level)">{{ levelText(row.level) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="sortNo" label="排序" width="70" />
            <el-table-column label="状态" width="80">
              <template #default="{ row }">
                <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="remark" label="备注" min-width="160" show-overflow-tooltip />
            <!--
              甲方需求：把「微信虚拟支付道具ID」显示出来，方便核对/测试。
              该值来自 sync_boost_package.mp_product_id（后端 SyncBoostPackage.mpProductId），
              下单时作为 requestVirtualPayment 的 productId 传给微信：
              SyncBoostUserServiceImpl#purchaseByWechatVirtualPay -> VirtualPaymentServiceImpl#createPayResponse。
            -->
            <el-table-column label="道具ID" min-width="130">
              <template #default="{ row }">
                <!-- 如实显示库里的值：未填显示"未绑定"；已填的原样显示，不做猜测/自动改写 -->
                <span v-if="row.mpProductId" class="boost-prop-id">{{ row.mpProductId }}</span>
                <el-tag v-else type="info" size="small">未绑定</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="170" fixed="right">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="openPackageDialog(row)">编辑</el-button>
                <el-button link type="warning" size="small" @click="handleGrant(row)">给用户开通</el-button>
                <el-button link type="danger" size="small" @click="handleDeletePackage(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="开通记录" name="grants">
          <div class="grant-toolbar">
            <el-input v-model="grantQueryUserId" placeholder="按用户ID筛选" clearable style="width: 200px" @keyup.enter="loadGrants" @clear="loadGrants" />
            <el-button @click="loadGrants">查询</el-button>
          </div>
          <el-table :data="grants" border v-loading="grantsLoading">
            <el-table-column prop="userId" label="用户ID" width="100" />
            <el-table-column prop="packageId" label="套餐ID" width="90" />
            <el-table-column label="加速级别" width="100">
              <template #default="{ row }">
                <el-tag :type="levelType(row.level)">{{ levelText(row.level) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="到期时间" min-width="170">
              <template #default="{ row }">{{ formatTime(row.expireTime) }}</template>
            </el-table-column>
            <el-table-column prop="source" label="来源" width="90" />
            <el-table-column label="操作" width="150" fixed="right">
              <template #default="{ row }">
                <el-button link type="warning" size="small" @click="handleGrant(null, row)">续期</el-button>
                <el-button link type="danger" size="small" @click="handleRevoke(row.userId)">取消</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 套餐编辑弹窗 -->
    <el-dialog v-model="packageDialogVisible" :title="packageForm.id ? '编辑套餐' : '新增套餐'" width="520px" destroy-on-close>
      <el-form :model="packageForm" label-width="100px">
        <el-form-item label="套餐名称" required>
          <el-input v-model="packageForm.name" placeholder="如：同步加速·优先" />
        </el-form-item>
        <el-form-item label="价格(元)">
          <el-input-number v-model="packageForm.priceYuan" :min="0" :precision="2" :step="1" style="width: 180px" />
        </el-form-item>
        <el-form-item label="时长(天)">
          <el-input-number v-model="packageForm.days" :min="1" :max="3650" style="width: 180px" />
        </el-form-item>
        <el-form-item label="加速级别">
          <el-select v-model="packageForm.level" style="width: 180px">
            <el-option label="普通" :value="1" />
            <el-option label="优先" :value="2" />
            <el-option label="极速" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="packageForm.sortNo" :min="0" style="width: 180px" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="packageForm.status" :active-value="1" :inactive-value="0" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="packageForm.remark" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="微信道具商品ID">
          <el-input v-model="packageForm.mpProductId" placeholder="可留空。填微信虚拟支付后台「道具管理」里的道具ID（字符串）" clearable maxlength="128" />
          <div class="boost-tip boost-tip-block">
            需先在微信虚拟支付后台「道具管理」新建道具并发布到线上版本，这里填该道具的道具ID（字符串，如 scb / yxc / qyb），且要求道具单价与套餐价格一致，否则小程序拉起支付会失败。只允许字母/数字/下划线，最长 128 个字符；留空 = 未绑定。
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="packageDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="packageSaving" @click="savePackage">保存</el-button>
      </template>
    </el-dialog>

    <!-- 开通/续期弹窗 -->
    <el-dialog v-model="grantDialogVisible" :title="grantRenew ? '续期加速' : '给用户开通加速'" width="460px" destroy-on-close>
      <el-form label-width="100px">
        <el-form-item label="用户ID" required>
          <el-input v-model="grantForm.userId" placeholder="商家用户ID" />
        </el-form-item>
        <el-form-item label="套餐">
          <el-select v-model="grantForm.packageId" placeholder="选择套餐（留空默认优先30天）" clearable style="width: 100%">
            <el-option v-for="pkg in packages" :key="pkg.id" :label="`${pkg.name}（${levelText(pkg.level)} ${pkg.days}天）`" :value="pkg.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="续期天数(可选)">
          <el-input-number v-model="grantForm.days" :min="1" :max="3650" style="width: 180px" />
          <span class="boost-tip" style="margin-left: 8px">不填用套餐默认天数；已有未到期自动累加</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="grantDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="grantSaving" @click="submitGrant">{{ grantRenew ? '续期' : '开通' }}</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  createSyncBoostPackage,
  deleteSyncBoostPackage,
  getSyncBoostGrants,
  getSyncBoostPackages,
  grantSyncBoost,
  revokeSyncBoost,
  updateSyncBoostPackage
} from '@/api'

const packages = ref([])
const packagesLoading = ref(false)
const grants = ref([])
const grantsLoading = ref(false)
const activePanel = ref('packages')
const grantQueryUserId = ref('')

const packageDialogVisible = ref(false)
const packageSaving = ref(false)
const packageForm = reactive({ id: null, name: '', priceYuan: 0, days: 30, level: 2, sortNo: 0, status: 1, remark: '', mpProductId: '' })

const grantDialogVisible = ref(false)
const grantSaving = ref(false)
const grantRenew = ref(false)
const grantForm = reactive({ userId: '', packageId: null, days: null })

function levelText(level) {
  return { 1: '普通', 2: '优先', 3: '极速' }[level] || '普通'
}

function levelType(level) {
  return { 1: 'info', 2: 'warning', 3: 'danger' }[level] || 'info'
}

function formatPrice(cent) {
  return `¥${((Number(cent) || 0) / 100).toFixed(2)}`
}

function formatTime(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ').slice(0, 19)
}

async function loadPackages() {
  packagesLoading.value = true
  try {
    const res = await getSyncBoostPackages()
    const data = res.data || res
    packages.value = data.data || data.items || data || []
  } catch (error) {
    ElMessage.error(error.message || '加载加速套餐失败')
  } finally {
    packagesLoading.value = false
  }
}

async function loadGrants() {
  grantsLoading.value = true
  try {
    const res = await getSyncBoostGrants({ userId: grantQueryUserId.value || undefined })
    const data = res.data || res
    grants.value = data.data || data.items || data || []
  } catch (error) {
    ElMessage.error(error.message || '加载开通记录失败')
  } finally {
    grantsLoading.value = false
  }
}

function openPackageDialog(row) {
  if (row) {
    Object.assign(packageForm, {
      id: row.id,
      name: row.name,
      priceYuan: (Number(row.priceCent) || 0) / 100,
      days: row.days,
      level: row.level,
      sortNo: row.sortNo,
      status: row.status === undefined ? 1 : row.status,
      remark: row.remark,
      mpProductId: row.mpProductId || ''
    })
  } else {
    Object.assign(packageForm, { id: null, name: '', priceYuan: 0, days: 30, level: 2, sortNo: 0, status: 1, remark: '', mpProductId: '' })
  }
  packageDialogVisible.value = true
}

async function savePackage() {
  if (!packageForm.name) {
    ElMessage.warning('请输入套餐名称')
    return
  }
  // 道具ID 校验：只允许字母/数字/下划线，长度按 sync_boost_package.mp_product_id varchar(128)。
  // 留空/清空都允许（清空后库里存 NULL = 未绑定）。
  // 注意：**不拦纯数字**——现网那行 id=1 的道具ID 就是 "1"（甲方自己会改），
  // 拦纯数字会导致他改价格/天数时被挡在弹框里，所以这里只做格式与长度校验。
  const mpProductId = String(packageForm.mpProductId || '').trim()
  if (mpProductId && !/^[A-Za-z0-9_]{1,128}$/.test(mpProductId)) {
    ElMessage.warning('道具ID格式不合法：只允许字母、数字、下划线（如 scb、yxc、qyb），最长 128 个字符')
    return
  }
  packageSaving.value = true
  try {
    const payload = {
      name: packageForm.name,
      priceCent: Math.round((Number(packageForm.priceYuan) || 0) * 100),
      days: packageForm.days,
      level: packageForm.level,
      sortNo: packageForm.sortNo,
      status: packageForm.status,
      remark: packageForm.remark,
      // 总是带上该字段：空串 = 清空（后端置 NULL）；后端据此区分"不修改"与"清空"
      mpProductId: mpProductId
    }
    if (packageForm.id) {
      await updateSyncBoostPackage(packageForm.id, payload)
    } else {
      await createSyncBoostPackage(payload)
    }
    ElMessage.success('保存成功')
    packageDialogVisible.value = false
    loadPackages()
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    packageSaving.value = false
  }
}

async function handleDeletePackage(row) {
  try {
    await ElMessageBox.confirm(`确认删除套餐「${row.name}」？`, '删除确认', { type: 'warning' })
  } catch (canceled) {
    return
  }
  try {
    await deleteSyncBoostPackage(row.id)
    ElMessage.success('已删除')
    loadPackages()
  } catch (error) {
    ElMessage.error(error.message || '删除失败')
  }
}

function handleGrant(pkg, grantRow) {
  grantRenew.value = Boolean(grantRow)
  Object.assign(grantForm, {
    userId: grantRow ? String(grantRow.userId) : '',
    packageId: pkg ? pkg.id : null,
    days: null
  })
  grantDialogVisible.value = true
}

async function submitGrant() {
  const userId = Number(grantForm.userId)
  if (!userId || userId <= 0) {
    ElMessage.warning('请输入正确的用户ID')
    return
  }
  grantSaving.value = true
  try {
    const res = await grantSyncBoost({
      userId,
      packageId: grantForm.packageId || undefined,
      days: grantForm.days || undefined
    })
    const data = res.data || res
    const grant = data.data || data
    ElMessage.success(grantRenew.value ? '续期成功' : '开通成功')
    grantDialogVisible.value = false
    loadGrants()
    if (activePanel.value !== 'grants') {
      activePanel.value = 'grants'
    }
  } catch (error) {
    ElMessage.error(error.message || '操作失败')
  } finally {
    grantSaving.value = false
  }
}

async function handleRevoke(userId) {
  try {
    await ElMessageBox.confirm(`确认取消用户 ${userId} 的加速权限？`, '取消确认', { type: 'warning' })
  } catch (canceled) {
    return
  }
  try {
    await revokeSyncBoost(userId)
    ElMessage.success('已取消')
    loadGrants()
  } catch (error) {
    ElMessage.error(error.message || '取消失败')
  }
}

onMounted(() => {
  loadPackages()
  loadGrants()
})
</script>

<style scoped>
.boost-toolbar {
  margin-bottom: 12px;
  display: flex;
  align-items: center;
  gap: 12px;
}

.boost-tip {
  color: #909399;
  font-size: 12px;
}

.boost-tip-block {
  display: block;
  line-height: 1.5;
  margin-top: 4px;
}

.boost-prop-id {
  font-family: Consolas, Monaco, monospace;
  font-size: 13px;
  color: #303133;
}

.grant-toolbar {
  margin-bottom: 12px;
}
</style>
