<template>
  <div class="admin-container">
    <el-card class="admin-card">
      <template #header>
        <div class="card-header">
          <span>管理员列表</span>
          <div class="button-group">
            <el-button type="primary" size="small" @click="handleAddAdmin">添加管理员</el-button>
            <el-button type="success" size="small" @click="fetchAdminList" style="margin-left: 5px;">刷新</el-button>
          </div>
        </div>
      </template>

      <!-- 管理端登录时长（可编辑，需求48）：走既有 system_config 读写接口，保存即时生效（仅对之后新登录生效） -->
      <el-alert
        class="admin-login-duration"
        type="success"
        :closable="false"
        show-icon
      >
        <template #title>
          管理端登录时长（当前生效）：{{ loginDurationText }}
          <el-tag size="small" :type="loginDurationSourceTagType" class="admin-login-duration-tag">
            {{ loginDurationSourceLabel }}
          </el-tag>
        </template>
        <template #default>
          <div class="admin-login-duration-source">{{ loginDurationSourceText }}</div>

          <div class="admin-login-duration-form">
            <el-radio-group v-model="loginDurationMode" @change="handleLoginDurationModeChange">
              <!-- 用 value 而不是 label：本仓库 element-plus 2.13.5 里 label 作为"值"已废弃，
                   虽然仍回落到 label，但会打 deprecation 警告；这里按新写法用 value -->
              <el-radio value="permanent">永久（不自动过期）</el-radio>
              <el-radio value="custom">自定义时长</el-radio>
            </el-radio-group>

            <div v-if="loginDurationMode === 'custom'" class="admin-login-duration-inputs">
              <el-input-number
                v-model="loginDurationAmount"
                :min="1"
                :max="loginDurationMaxAmount"
                :precision="0"
                :step="1"
                controls-position="right"
                style="width: 160px"
              />
              <el-select v-model="loginDurationUnit" style="width: 100px; margin-left: 8px">
                <el-option label="小时" value="hour" />
                <el-option label="天" value="day" />
              </el-select>
              <span class="admin-login-duration-hint">
                约 {{ loginDurationPreviewText }}
              </span>
            </div>

            <div class="admin-login-duration-buttons">
              <el-button type="primary" size="small" :loading="savingLoginDuration" @click="handleSaveLoginDuration">
                保存
              </el-button>
              <el-button size="small" :loading="savingLoginDuration" @click="handleSaveLoginDurationPermanent">
                恢复默认（永久）
              </el-button>
            </div>
          </div>

          <div class="admin-login-duration-note">
            保存后<strong>即时生效</strong>，但只对之后<strong>新登录</strong>签发的 token 生效：已经在用的 token 不会被延长或缩短，也不会被踢下线，
            要看到新时长需要重新登录一次。取值范围 1 分钟 ~ 100 年；「永久」在库里存 <code>0</code>（后端也接受 <code>-1</code>，两者等价于 100 年）。
          </div>
        </template>
      </el-alert>

      <el-table :data="adminList" border style="width: 100%">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="userName" label="账号" width="250" />
        <el-table-column prop="realName" label="姓名" width="250" />
<!--        <el-table-column label="角色" width="120">
          <template #default="scope">
            {{ scope.row.roles[0].name }}
          </template>
        </el-table-column>-->
        <el-table-column prop="phone" label="手机号" width="250" />
        <el-table-column prop="email" label="邮箱" width="250" />
        <el-table-column prop="status" label="状态" width="250">
          <template #default="scope">
            <el-tag :type="scope.row.status === 0 ? 'success' : 'info'">
              {{ scope.row.status === 0 ? '正常' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="lastLoginTime" label="最后登录时间" width="250" />
        <el-table-column label="操作" width="350" fixed="right">
          <template #default="scope">
            <el-button type="primary" size="small" @click="handleEdit(scope.row)">编辑</el-button>
            <el-button type="success" size="small" @click="handleConfigAdminPermission(scope.row)">权限分配</el-button>
            <el-button type="warning" size="small" @click="handleResetPassword(scope.row)">重置密码</el-button>
            <el-button type="danger" size="small" @click="handleDelete(scope.row)"
              v-if="scope.row.userName !== 'admin'">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-container">
        <el-pagination background layout="total, sizes, prev, pager, next, jumper" :total="total" :page-size="pageSize"
          :current-page="currentPage" @size-change="handleSizeChange" @current-change="handleCurrentChange" />
      </div>
    </el-card>

    <!-- 角色管理 -->
<!--    <el-card class="admin-card" style="margin-top: 20px;">
      <template #header>
        <div class="card-header">
          <span>角色管理</span>
          <el-button type="primary" size="small" @click="handleAddRole">添加角色</el-button>
        </div>
      </template>

      <el-table :data="roleList" border style="width: 100%">
        <el-table-column prop="id" label="ID" width="80" />
        <el-table-column prop="name" label="角色名称" width="150" />
        <el-table-column prop="description" label="描述" min-width="200" />
        <el-table-column prop="adminCount" label="管理员数量" width="120" />
        <el-table-column prop="status" label="状态" width="100">
          <template #default="scope">
            <el-switch v-model="scope.row.status" :active-value="1" :inactive-value="0"
              @change="handleRoleStatusChange(scope.row)" :disabled="scope.row.code === 'admin'" />
          </template>
        </el-table-column>
        <el-table-column label="操作" width="250" fixed="right">
          <template #default="scope">
            <el-button type="primary" size="small" @click="handleEditRole(scope.row)"
              :disabled="scope.row.code === 'admin'">
              编辑
            </el-button>
            <el-button type="success" size="small" @click="handleConfigPermission(scope.row)">
              权限配置
            </el-button>
            <el-button type="danger" size="small" @click="handleDeleteRole(scope.row)"
              v-if="scope.row.code !== 'admin' && scope.row.adminCount === 0">
              删除
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>-->

    <!-- 添加/编辑管理员对话框 -->
    <el-dialog v-model="adminDialogVisible" :title="isEdit ? '编辑管理员' : '添加管理员'" width="600px" @closed="adminClosed">
      <el-form ref="adminFormRef" :model="adminForm" :rules="adminRules" label-width="120px">
        <el-form-item label="账号" prop="userName">
          <el-input v-model="adminForm.userName" placeholder="请输入账号" />
        </el-form-item>
        <el-form-item label="姓名" prop="realName">
          <el-input v-model="adminForm.realName" placeholder="请输入姓名" />
        </el-form-item>
        <el-form-item label="性别">
          <el-radio-group v-model="adminForm.gender">
            <el-radio :value="0" >男</el-radio>
            <el-radio :value="1" >女</el-radio>
          </el-radio-group>
        </el-form-item>
<!--        <el-form-item label="部门">
          <el-select v-model="selectLabel" placeholder="请选择部门" @visible-change="handleVisibleChange"
            class="select-dept">
            <el-option hidden scroll></el-option>
            <el-option :value="selectValue" :label="selectLabel">
              <el-tree :data="dept" :props="deptProps" lazy :load="loadNode" node-key="selectDepts"
                @node-click="handleNodeClick"></el-tree>
            </el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="岗位">
          <el-select v-model="adminForm.jobsId" placeholder="请选择岗位">
            <el-option v-for="item in jobs" :key="item.id" :value="item.id" :label="item.name"></el-option>
          </el-select>
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="adminForm.roleId" placeholder="请选择角色" style="width: 100%;">
            <el-option v-for="item in allRoles" :key="item.id" :label="item.name" :value="item.id"
              :disabled="item.status === 0" />
          </el-select>
        </el-form-item>-->
        <!-- 需求 4：编辑账号时也要能改登录密码（留空=不修改，后端 updateUser 已按此语义处理） -->
        <el-form-item :label="isEdit ? '新登录密码' : '密码'" prop="password">
          <el-input
            v-model="adminForm.password"
            :placeholder="isEdit ? '留空表示不修改登录密码' : '请输入密码'"
            type="password"
            show-password
            autocomplete="new-password"
          />
        </el-form-item>
        <el-form-item :label="isEdit ? '新操作码' : '操作码'" prop="operationCode">
          <el-input
            v-model="adminForm.operationCode"
            :placeholder="isEdit ? '留空表示不修改操作码' : '请输入操作码'"
            type="password"
            show-password
            autocomplete="new-password"
          />
        </el-form-item>
<!--        <el-form-item label="确认密码" prop="confirmPassword" v-if="!isEdit">
          <el-input v-model="adminForm.confirmPassword" placeholder="请再次输入密码" type="password" show-password />
        </el-form-item>-->
        <el-form-item label="手机号" prop="phone">
          <el-input v-model="adminForm.phone" placeholder="请输入手机号" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="adminForm.email" placeholder="请输入邮箱" />
        </el-form-item>
        <el-form-item label="IP限制" prop="ipRestriction">
          <el-input
            v-model="adminForm.ipRestriction"
            type="textarea"
            :rows="2"
            placeholder="允许登录的IP白名单，多个用逗号或换行分隔；支持 192.168.1.*、10.0.0.0/8；留空不限制"
          />
        </el-form-item>
        <el-form-item label="地区访问限制" prop="regionRestriction">
          <el-input
            v-model="adminForm.regionRestriction"
            type="textarea"
            :rows="2"
            placeholder="允许登录的国家/省/市关键词，可直接填中文，如 洛阳、郑州；多个用逗号或换行分隔；留空不限制"
          />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="adminForm.status">
            <el-radio  :value="0">正常</el-radio>
            <el-radio  :value="1">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注" prop="remark">
          <el-input v-model="adminForm.remark" type="textarea" placeholder="请输入备注" />
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="adminDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitAdminForm">确定</el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 添加/编辑角色对话框 -->
    <el-dialog v-model="roleDialogVisible" :title="isEditRole ? '编辑角色' : '添加角色'" width="600px">
      <el-form ref="roleFormRef" :model="roleForm" :rules="roleRules" label-width="120px">
        <el-form-item label="角色名称" prop="name">
          <el-input v-model="roleForm.name" placeholder="请输入角色名称" />
        </el-form-item>
        <el-form-item label="角色编码" prop="code">
          <el-input v-model="roleForm.code" placeholder="请输入角色编码" :disabled="isEditRole" />
        </el-form-item>
        <el-form-item label="描述" prop="description">
          <el-input v-model="roleForm.description" type="textarea" rows="3" placeholder="请输入角色描述" />
        </el-form-item>
        <el-form-item label="状态" prop="status">
          <el-radio-group v-model="roleForm.status">
            <el-radio :label="1">启用</el-radio>
            <el-radio :label="0">禁用</el-radio>
          </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="roleDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="submitRoleForm">确定</el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 权限配置对话框 -->
    <el-dialog v-model="permissionDialogVisible" title="权限配置" width="700px">
      <div v-if="currentRole" class="permission-title">
        角色：{{ currentRole.name }}
      </div>

      <el-tree ref="permissionTreeRef" :data="permissionTree" :props="{ label: 'name', children: 'children' }"
        node-key="id" show-checkbox default-expand-all />

      <template #footer>
        <span class="dialog-footer">
          <el-button @click="permissionDialogVisible = false">取消</el-button>
          <el-button type="primary" @click="handleSavePermissions">保存</el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 管理员权限分配对话框 -->
    <el-dialog v-model="adminPermissionDialogVisible" title="管理员权限分配" width="780px" :close-on-click-modal="false"
      @closed="handleAdminPermissionDialogClosed">
      <div v-if="adminPermissionInfo" class="permission-title">
        管理员：{{ adminPermissionInfo.realName || adminPermissionInfo.userName }}（{{ adminPermissionInfo.userName }}）
        <el-tag v-if="adminPermissionInfo.superAdmin" type="warning" size="small" class="permission-tag">超级管理员</el-tag>
        <el-tag v-else-if="adminPermissionInfo.configured" type="success" size="small" class="permission-tag">已配置权限</el-tag>
        <el-tag v-else type="info" size="small" class="permission-tag">未配置（当前等于全部权限）</el-tag>
      </div>

      <div v-loading="adminPermissionLoading" element-loading-text="权限数据加载中..." class="admin-permission-body">
        <el-alert v-if="isSuperAdminTarget" title="该管理员为超级管理员，拥有全部权限，不支持分配或修改权限。" type="warning"
          :closable="false" show-icon class="admin-permission-alert" />
        <el-alert v-else-if="adminPermissionInfo && !adminPermissionInfo.configured"
          title="该管理员从未配置过权限，当前等于拥有全部权限（兼容历史账号，避免旧账号被锁死）；保存后将以当前勾选结果精确限制，配置会写入数据库、重启不丢失；点击「恢复默认」可清除配置并恢复全部权限。"
          type="info" :closable="false" show-icon class="admin-permission-alert" />
        <el-alert v-else-if="adminPermissionInfo && adminPermissionInfo.configured && checkedCodes.length === 0"
          title="该管理员已被配置为「不勾选任何权限」，即没有任何后台细分权限；如需恢复全部权限请点击「恢复默认」，否则请勾选后再保存。"
          type="warning" :closable="false" show-icon class="admin-permission-alert" />

        <div v-if="permissionCatalog.length > 0 && !isSuperAdminTarget" class="admin-permission-toolbar">
          <el-button type="primary" link size="small" @click="handleCheckAllPermissions">全选</el-button>
          <el-button type="info" link size="small" @click="handleClearCheckedPermissions">清空勾选</el-button>
          <span class="admin-permission-checked-count">已选 {{ checkedCodes.length }} 项</span>
        </div>

        <el-empty v-if="permissionCatalog.length === 0 && !adminPermissionLoading" description="暂无可分配的权限"
          :image-size="80" />
        <el-card v-for="group in permissionGroups" :key="group.group" shadow="never" class="admin-permission-group-card">
          <template #header>
            <span class="admin-permission-group-title">{{ group.group }}</span>
          </template>
          <el-checkbox-group v-model="checkedCodes" :disabled="isSuperAdminTarget" class="admin-permission-checkbox-group">
            <el-checkbox v-for="item in group.items" :key="item.code" :value="item.code" border :title="item.description">
              {{ item.name }}
            </el-checkbox>
          </el-checkbox-group>
        </el-card>
      </div>

      <template #footer>
        <span class="dialog-footer">
          <el-button type="danger" plain :disabled="adminPermissionLoading || adminPermissionSaving || !adminPermissionInfo || isSuperAdminTarget"
            @click="handleResetAdminPermissions">恢复默认</el-button>
          <el-button :disabled="adminPermissionSaving" @click="adminPermissionDialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="adminPermissionSaving"
            :disabled="adminPermissionLoading || !adminPermissionInfo || isSuperAdminTarget"
            @click="handleSaveAdminPermissions">保存</el-button>
        </span>
      </template>
    </el-dialog>

    <!-- 重置密码对话框（需求 4：短信验证码重置登录密码 / 操作密码） -->
    <el-dialog v-model="passwordDialogVisible" title="重置密码" width="540px" :close-on-click-modal="false">
      <el-form ref="passwordFormRef" :model="passwordForm" :rules="passwordRules" label-width="110px">
        <el-form-item label="管理员">
          <span>{{ passwordForm.realName || passwordForm.userName }}（{{ passwordForm.userName }}）</span>
        </el-form-item>
        <el-form-item label="绑定手机号">
          <span>{{ maskedPhone || '未绑定手机号' }}</span>
        </el-form-item>
        <el-form-item label="密码类型" prop="passwordType">
          <el-radio-group v-model="passwordForm.passwordType">
            <el-radio value="LOGIN">登录密码</el-radio>
            <el-radio value="OPERATION">操作密码</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="短信验证码" prop="smsCode">
          <div style="display: flex; gap: 8px; width: 100%">
            <el-input v-model="passwordForm.smsCode" placeholder="请输入短信验证码" maxlength="6" />
            <el-button
              style="flex-shrink: 0; width: 130px"
              :disabled="smsCountdown > 0 || !hasBoundPhone"
              :loading="smsSending"
              @click="handleSendResetCode"
            >
              {{ smsCountdown > 0 ? `${smsCountdown} 秒后重发` : '发送验证码' }}
            </el-button>
          </div>
        </el-form-item>
        <el-form-item label="新密码" prop="password">
          <el-input v-model="passwordForm.password" placeholder="6~64 个字符" type="password" show-password autocomplete="new-password" />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="passwordForm.confirmPassword" placeholder="请再次输入新密码" type="password" show-password autocomplete="new-password" />
        </el-form-item>
        <el-alert
          type="warning"
          :closable="false"
          show-icon
          title="验证码发送到该管理员绑定的手机号；重置成功后该账号其它在线会话会被强制下线。"
        />
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="passwordDialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="passwordSubmitting" @click="handleResetPasswordSubmit">确定</el-button>
        </span>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted, toRaw, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getAdminList,
  addAdmin,
  updateAdmin,
  deleteAdmin,
  getRoleList,
  addRole,
  updateRole,
  deleteRole,
  getRolePermissions,
  updateRolePermissions,
  updatePassword,
  getAllRoles,
  getDept,
  getDeptFromId,
  getJob, getAdministratorList, addUser, addAdministrator, updateAdministrator, deleteAdministrator,
  sendAdminPasswordResetCode, resetAdminPasswordBySms,
  getAdminPermissionCatalog, getAdminPermissionInfo, assignAdminPermissions, resetAdminPermissions,
  fetchAdminLoginDurationConfigRaw, updateAdminLoginDurationConfig,
  ADMIN_LOGIN_DURATION_PERMANENT_VALUE, ADMIN_LOGIN_DURATION_PERMANENT_MS,
  ADMIN_LOGIN_DURATION_MIN_MS, ADMIN_LOGIN_DURATION_YML_FALLBACK_MS,
  ADMIN_LOGIN_DURATION_SOURCE_DB, ADMIN_LOGIN_DURATION_SOURCE_YML
} from '@/api'
import { useStore } from 'vuex'
import { deepClone } from '@/utils'

// 管理员列表相关
const adminList = ref([])
const adminDialogVisible = ref(false)
const adminFormRef = ref(null)
const isEdit = ref(false)
const searchKeyword = ref('')
const currentAdmin = ref(null)
const allRoles = ref([])
const dept = ref([])
const deptProps = {
  children: 'children',
  label: 'label',
  hasChildren: (data, node) => !data.hasChildren
}
const selectValue = ref("")
const selectLabel = ref("")
const jobs = ref([])
const adminDialog = ref(null)

// 角色列表相关
const roleList = ref([])
const roleDialogVisible = ref(false)
const roleFormRef = ref(null)
const isEditRole = ref(false)

// 权限相关
const permissionDialogVisible = ref(false)
const permissionTreeRef = ref(null)
const currentRole = ref(null)
const permissionData = ref([])

// 管理员权限分配相关
const adminPermissionDialogVisible = ref(false)
const adminPermissionLoading = ref(false)
const adminPermissionSaving = ref(false)
// 可分配权限清单（GET /administrator/permissions/catalog → AdminPermissionItemVO[]）
const permissionCatalog = ref([])
// 已勾选权限编码集合（回填自 AdminPermissionInfoVO.permissionCodes）
const checkedCodes = ref([])
// 当前管理员的权限信息（AdminPermissionInfoVO）
const adminPermissionInfo = ref(null)

// 可分配权限按 group 分组（保持后端返回顺序）
const permissionGroups = computed(() => {
  const groups = []
  const indexMap = {}
  permissionCatalog.value.forEach(item => {
    const key = item.group || '其他'
    if (indexMap[key] === undefined) {
      indexMap[key] = groups.length
      groups.push({ group: key, items: [] })
    }
    groups[indexMap[key]].items.push(item)
  })
  return groups
})

// 全部可分配权限编码
const allPermissionCodes = computed(() => permissionCatalog.value.map(item => item.code))

// 目标管理员是否为超级管理员（超管拥有全部权限，禁用编辑）
const isSuperAdminTarget = computed(() => !!(adminPermissionInfo.value && adminPermissionInfo.value.superAdmin))

// 密码相关
const passwordDialogVisible = ref(false)
const passwordFormRef = ref(null)
const passwordForm = reactive({
  id: null,
  userName: '',
  realName: '',
  phone: '',
  passwordType: 'LOGIN', // LOGIN=登录密码，OPERATION=操作密码
  smsCode: '',
  password: '',
  confirmPassword: ''
})
// 短信验证码：发送中/倒计时，避免重复点击被后端限频拦截
const smsSending = ref(false)
const smsCountdown = ref(0)
const passwordSubmitting = ref(false)
let smsTimer = null

const hasBoundPhone = computed(() => !!String(passwordForm.phone || '').trim())
const maskedPhone = computed(() => {
  const phone = String(passwordForm.phone || '').trim()
  if (phone.length < 7) return phone
  return `${phone.slice(0, 3)}****${phone.slice(-4)}`
})

// 分页相关
const total = ref(adminList.value.length)
const pageSize = ref(10)
const currentPage = ref(1)

// 管理员表单
const adminForm = reactive({
  id: "",
  userName: "",
  phone: "",
  realName: "",
  email: "",
  deptId: 0,
  jobsId: 0,
  gender: 0,
  status: 0,
  roleId: 0,
  password: "",
  operationCode: "",
  ipRestriction: "",
  regionRestriction: "",
  confirmPassword: "",
  // remark 在对话框里绑定了 v-model，但原 reactive 里没声明，
  // 结果是"编辑一次带备注的行"后该字段才被动态加上、并残留到下一次新增
  remark: ""
})

// 角色表单
const roleForm = reactive({
  id: null,
  name: '',
  code: '',
  description: '',
  status: 1
})

// 权限树形数据
const permissionTree = ref([
  {
    id: 1,
    name: '系统管理',
    children: [
      { id: 101, name: '管理员管理' },
      { id: 102, name: '角色管理' },
      { id: 103, name: '菜单管理' },
      { id: 104, name: '权限管理' }
    ]
  },
  {
    id: 2,
    name: '用户管理',
    children: [
      { id: 201, name: '用户列表' },
      { id: 202, name: '用户详情' },
      { id: 203, name: '用户统计' }
    ]
  },
  {
    id: 3,
    name: '商品管理',
    children: [
      { id: 301, name: '商品列表' },
      { id: 302, name: '商品分类' },
      { id: 303, name: '商品标签' },
      { id: 304, name: '商品评价' }
    ]
  },
  {
    id: 4,
    name: '订单管理',
    children: [
      { id: 401, name: '订单列表' },
      { id: 402, name: '订单详情' },
      { id: 403, name: '订单统计' },
      { id: 404, name: '售后管理' }
    ]
  },
  {
    id: 5,
    name: '财务管理',
    children: [
      { id: 501, name: '交易记录' },
      { id: 502, name: '结算管理' },
      { id: 503, name: '退款管理' },
      { id: 504, name: '发票管理' }
    ]
  },
  {
    id: 6,
    name: '消息管理',
    children: [
      { id: 601, name: '消息列表' },
      { id: 602, name: '消息发送' },
      { id: 603, name: '消息模板' }
    ]
  },
  {
    id: 7,
    name: '系统设置',
    children: [
      { id: 701, name: '会员套餐' },
      { id: 702, name: '分销商设置' },
      { id: 703, name: '支付配置' },
      { id: 704, name: '域名设置' },
      { id: 705, name: '代理商设置' }
    ]
  }
])

// 管理员表单验证规则
const adminRules = {
  userName: [
    { required: true, message: '请输入账号', trigger: 'blur' },
    { min: 3, max: 20, message: '长度在 3 到 20 个字符', trigger: 'blur' }
  ],
  realName: [
    { required: true, message: '请输入姓名', trigger: 'blur' }
  ],
  roleId: [
    { required: true, message: '请选择角色', trigger: 'change' }
  ],
  password: [
    // 新增必填；编辑时留空表示"不修改"，填了才校验长度
    {
      validator: (rule, value, callback) => {
        if (!isEdit.value && !value) return callback(new Error('请输入密码'))
        if (value && (value.length < 6 || value.length > 64)) {
          return callback(new Error('密码长度应为6到64个字符'))
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  operationCode: [
    {
      validator: (rule, value, callback) => {
        if (!isEdit.value && !value) return callback(new Error('请输入操作码'))
        if (value && (value.length < 6 || value.length > 64)) {
          return callback(new Error('操作码长度应为6到64个字符'))
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== adminForm.value.password) {
          callback(new Error('两次输入密码不一致'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ],
  phone: [
    { pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号码', trigger: 'blur' }
  ],
  email: [
    { type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' }
  ]
}

// 角色表单验证规则
const roleRules = {
  name: [
    { required: true, message: '请输入角色名称', trigger: 'blur' }
  ],
  code: [
    { required: true, message: '请输入角色编码', trigger: 'blur' },
    { pattern: /^[a-z][a-z0-9_]*$/, message: '角色编码只能包含小写字母、数字和下划线，且必须以字母开头', trigger: 'blur' }
  ]
}

// 密码表单验证规则
const passwordRules = {
  passwordType: [
    { required: true, message: '请选择要重置的密码类型', trigger: 'change' }
  ],
  smsCode: [
    { required: true, message: '请输入短信验证码', trigger: 'blur' },
    { pattern: /^\d{4,8}$/, message: '验证码为 4~8 位数字', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 64, message: '密码长度应为6到64个字符', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== passwordForm.password) {
          callback(new Error('两次输入密码不一致'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ]
}

// 获取管理员列表
const fetchAdminList = () => {
  getAdministratorList({
    page: currentPage.value,
    // GET /administrator/list 的分页参数是 page/pageSize/status
    // （_backend_routes.txt:285；AdministratorController.java:45-48），没有 limit
    pageSize: pageSize.value,
    keyword: searchKeyword.value
  }).then(res => {
    console.log(res)
    if(res.data && res.data.code === 200) {
      // 该接口返回 ResultPageResultAdministrator（PageResult）→ 列表字段是 items/total
      adminList.value = res.data.data.items || res.data.data.records || []
      total.value = res.data.data.total
    }
  }).catch(error => {
    ElMessage.error('获取管理员列表失败: ' + error.message)
  })
}

// 获取角色列表
const fetchRoleList = () => {
  /*getRoleList().then(response => {
    roleList.value = response.data.list || []
  }).catch(error => {
    ElMessage.error('获取角色列表失败: ' + error.message)
  })*/
}

// 返回所有角色
const fetchAllRoles = () => {
  /*getAllRoles().then(res => {
    console.log('所有角色=》', res)
    allRoles.value = res.data
  })*/
}

const handleVisibleChange = () => {
  getDept().then(res => {
    console.log('dept==>', res)
    dept.value = res.data.content
  }).catch(err => {
    ElMessage.error(err)
  })
}

// 添加管理员
const handleAddAdmin = async () => {
  isEdit.value = false
  // 正确重置表单
  // 注意必须连 remark 一起重置：原实现漏了 remark，导致"先编辑某行（带备注）→ 再点添加管理员"时，
  // 上一条的备注会被静默带进新账号（submitAdminForm 里 remark 是会被提交的字段）。
  Object.assign(adminForm, {
    id: "",
    userName: "",
    phone: "",
    realName: "",
    email: "",
    deptId: 0,
    jobsId: 0,
    gender: 0,
    status: 0,
    roleId: 0,
    password: "",
    operationCode: "",
    ipRestriction: "",
    regionRestriction: "",
    confirmPassword: "",
    remark: ""
  })

  adminDialogVisible.value = true
  // 在下一个事件循环重置表单验证状态
  nextTick(() => {
    adminFormRef.value?.resetFields()
    adminFormRef.value?.clearValidate()
  }, 0)
}

const adminClosed = () => {
  adminFormRef.value.resetFields()
  console.log(adminForm.value)
}

// 编辑管理员
const handleEdit = (row) => {
  isEdit.value = true
  console.log('当前行==》', row)
  // 使用结构化克隆确保数据正确复制
  const clonedRow = deepClone(row)
  // 确保表单字段与行数据字段匹配
  adminForm.id = clonedRow.id || ''
  adminForm.userName = clonedRow.userName || ''
  adminForm.realName = clonedRow.realName || ''
  adminForm.phone = clonedRow.phone || ''
  adminForm.email = clonedRow.email || ''
  adminForm.gender = clonedRow.gender || 0
  adminForm.status = clonedRow.status !== undefined ? clonedRow.status : 0
  adminForm.remark = clonedRow.remark || ''
  adminForm.ipRestriction = clonedRow.ipRestriction || ''
  adminForm.regionRestriction = clonedRow.regionRestriction || ''
  // 密码和操作码的哈希不会由后端返回；编辑时留空表示保持原值。
  adminForm.password = ''
  adminForm.operationCode = ''
  adminDialogVisible.value = true

  // 在下一个事件循环重置表单验证状态
  nextTick(() => {
    adminFormRef.value?.clearValidate()
  })
}

// 重置密码（需求 4：短信验证码重置登录密码 / 操作密码）
const handleResetPassword = (row) => {
  passwordForm.id = row.id
  passwordForm.userName = row.userName || ''
  passwordForm.realName = row.realName || ''
  passwordForm.phone = row.phone || ''
  passwordForm.passwordType = 'LOGIN'
  passwordForm.smsCode = ''
  passwordForm.password = ''
  passwordForm.confirmPassword = ''
  resetSmsCountdown()
  if (!hasBoundPhone.value) {
    ElMessage.warning('该管理员未绑定手机号，无法通过短信重置密码，请先在「编辑」中补全手机号')
  }
  passwordDialogVisible.value = true
  // 在下一个事件循环重置表单验证状态
  setTimeout(() => {
    passwordFormRef.value?.clearValidate()
  }, 0)
}

const clearSmsTimer = () => {
  if (smsTimer) {
    clearInterval(smsTimer)
    smsTimer = null
  }
}

const resetSmsCountdown = () => {
  clearSmsTimer()
  smsCountdown.value = 0
}

// 发送重置验证码（走管理员绑定手机号，复用现有短信服务）
const handleSendResetCode = async () => {
  if (!hasBoundPhone.value) {
    ElMessage.warning('该管理员未绑定手机号，无法发送验证码')
    return
  }
  smsSending.value = true
  try {
    await sendAdminPasswordResetCode({
      adminId: passwordForm.id,
      passwordType: passwordForm.passwordType
    })
    ElMessage.success('验证码已发送，请查收短信')
    smsCountdown.value = 60
    clearSmsTimer()
    smsTimer = setInterval(() => {
      smsCountdown.value -= 1
      if (smsCountdown.value <= 0) clearSmsTimer()
    }, 1000)
  } catch (error) {
    ElMessage.error(error?.response?.data?.message || error.message || '验证码发送失败')
  } finally {
    smsSending.value = false
  }
}

// 删除管理员
const handleDelete = (row) => {
  if (row.userName === 'admin') {
    ElMessage.warning('超级管理员不能删除')
    return
  }

  ElMessageBox.confirm(
    `确定要删除管理员 ${row.userName} 吗？`,
    '警告',
    {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    }
  ).then(() => {
    deleteAdministrator(row.id).then(() => {
      ElMessage.success('管理员删除成功')
      fetchAdminList()
    }).catch(error => {
      ElMessage.error('删除失败: ' + error.message)
    })
  }).catch(() => { })
}

// 提交管理员表单
const submitAdminForm = () => {
  adminFormRef.value.validate((valid) => {
    if (valid) {
      if (isEdit.value) {
        // 编辑管理员
        console.log('编辑的表单==>', adminForm)
        updateAdministrator(adminForm).then(() => {
          ElMessage.success('管理员信息更新成功')
          adminDialogVisible.value = false
          fetchAdminList()
        }).catch(error => {
          ElMessage.error('更新失败: ' + error.message)
        })
      } else {
        // 添加管理员
        console.log('添加的表单==>', adminForm)
        let form = {
          userName: adminForm.userName,
          realName: adminForm.realName,
          password: adminForm.password,
          operationCode: adminForm.operationCode,
          ipRestriction: adminForm.ipRestriction,
          regionRestriction: adminForm.regionRestriction,
          gender: adminForm.gender,
          phone: adminForm.phone,
          email: adminForm.email,
          status: adminForm.status,
          remark: adminForm.remark,
        }
        addAdministrator(form).then(() => {
          ElMessage.success('管理员添加成功')
          adminDialogVisible.value = false
          fetchAdminList()
        }).catch(error => {
          ElMessage.error('添加失败: ' + error.message)
        })
      }
    }
  })
}

// 添加角色
const handleAddRole = () => {
  isEditRole.value = false
  Object.keys(roleForm).forEach(key => {
    if (key === 'status') {
      roleForm[key] = 1
    } else {
      roleForm[key] = ''
    }
  })
  roleDialogVisible.value = true
  // 在下一个事件循环重置表单验证状态
  setTimeout(() => {
    roleFormRef.value?.resetFields()
  }, 0)
}

// 编辑角色
const handleEditRole = (row) => {
  isEditRole.value = true
  Object.keys(roleForm).forEach(key => {
    roleForm[key] = row[key]
  })
  roleDialogVisible.value = true
  // 在下一个事件循环重置表单验证状态
  setTimeout(() => {
    roleFormRef.value?.resetFields()
  }, 0)
}

// 角色状态变更
const handleRoleStatusChange = (row) => {
  // 在实际应用中，这里应该调用API修改状态
  const statusText = row.status === 1 ? '启用' : '禁用'
  ElMessage.success(`角色 "${row.name}" 已${statusText}`)

  // 如果禁用角色，应该提醒用户关联的管理员将无法登录
  if (row.status === 0 && row.adminCount > 0) {
    ElMessage.warning(`该角色下有 ${row.adminCount} 个管理员，状态变更后这些管理员将无法登录系统`)
  }
}

// 删除角色
const handleDeleteRole = (row) => {
  if (row.code === 'admin') {
    ElMessage.warning('超级管理员角色不能删除')
    return
  }

  if (row.adminCount > 0) {
    ElMessage.warning('该角色下存在管理员，不能删除')
    return
  }

  ElMessageBox.confirm(
    `确定要删除角色 ${row.name} 吗？`,
    '警告',
    {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    }
  ).then(() => {
    deleteRole(row.id).then(() => {
      ElMessage.success('角色删除成功')
      fetchRoleList()
    }).catch(error => {
      ElMessage.error('删除失败: ' + error.message)
    })
  }).catch(() => { })
}

// 提交角色表单
const submitRoleForm = () => {
  roleFormRef.value.validate((valid) => {
    if (valid) {
      if (isEditRole.value) {
        // 编辑角色
        updateRole(roleForm).then(() => {
          ElMessage.success('角色更新成功')
          roleDialogVisible.value = false
          fetchRoleList()
        }).catch(error => {
          ElMessage.error('更新失败: ' + error.message)
        })
      } else {
        // 添加角色
        addRole(roleForm).then(() => {
          ElMessage.success('角色添加成功')
          roleDialogVisible.value = false
          fetchRoleList()
        }).catch(error => {
          ElMessage.error('添加失败: ' + error.message)
        })
      }
    }
  })
}

// 配置权限
const handleConfigPermission = (row) => {
  currentRole.value = row
  permissionDialogVisible.value = true

  // 根据角色加载权限数据，选中已有权限
  // 在实际应用中，这里应该调用API获取角色的权限数据

  // 模拟超级管理员拥有所有权限
  if (row.code === 'admin') {
    // 获取所有权限ID
    const allPermissionIds = []
    const collectIds = (nodes) => {
      nodes.forEach(node => {
        allPermissionIds.push(node.id)
        if (node.children && node.children.length > 0) {
          collectIds(node.children)
        }
      })
    }
    collectIds(permissionTree.value)

    // 在nextTick后设置选中状态，确保树已经渲染完成
    setTimeout(() => {
      permissionTreeRef.value.setCheckedKeys(allPermissionIds)
    }, 0)
  } else if (row.code === 'operator') {
    // 模拟运营管理员权限
    setTimeout(() => {
      permissionTreeRef.value.setCheckedKeys([2, 201, 202, 203, 3, 301, 302, 303, 304, 4, 401, 402, 403, 404, 6, 601, 602, 603])
    }, 0)
  } else if (row.code === 'finance') {
    // 模拟财务管理员权限
    setTimeout(() => {
      permissionTreeRef.value.setCheckedKeys([4, 401, 402, 403, 5, 501, 502, 503, 504])
    }, 0)
  } else if (row.code === 'customer') {
    // 模拟客服管理员权限
    setTimeout(() => {
      permissionTreeRef.value.setCheckedKeys([2, 201, 202, 4, 401, 402, 404, 6, 601, 602])
    }, 0)
  } else {
    // 其他角色没有权限
    setTimeout(() => {
      permissionTreeRef.value.setCheckedKeys([])
    }, 0)
  }
}

// 保存权限设置
const handleSavePermissions = () => {
  // 获取选中的权限ID
  const checkedIds = []
  const getCheckedIds = (data) => {
    data.forEach(item => {
      if (item.checked) {
        checkedIds.push(item.id)
      }
      if (item.children && item.children.length > 0) {
        getCheckedIds(item.children)
      }
    })
  }
  getCheckedIds(permissionData.value)

  updateRolePermissions({
    roleId: currentRole.value.id,
    permissions: checkedIds
  }).then(() => {
    ElMessage.success('权限设置成功')
    permissionDialogVisible.value = false
  }).catch(error => {
    ElMessage.error('权限设置失败: ' + error.message)
  })
}

// 配置管理员权限（权限分配）：打开对话框并加载可分配权限清单 + 该管理员已配置权限
const handleConfigAdminPermission = (row) => {
  currentAdmin.value = row
  permissionCatalog.value = []
  checkedCodes.value = []
  adminPermissionInfo.value = null
  adminPermissionDialogVisible.value = true
  loadAdminPermissionData(row)
}

// 加载可分配权限清单与当前管理员的权限配置（并行请求，成功即回填勾选）
const loadAdminPermissionData = (row) => {
  adminPermissionLoading.value = true
  Promise.all([
    getAdminPermissionCatalog(),
    getAdminPermissionInfo(row.id)
  ]).then(([catalogRes, infoRes]) => {
    if (!adminPermissionDialogVisible.value) return
    if (catalogRes.data && catalogRes.data.code === 200) {
      permissionCatalog.value = catalogRes.data.data || []
    } else {
      ElMessage.error((catalogRes.data && catalogRes.data.message) || '加载可分配权限失败')
      adminPermissionDialogVisible.value = false
      return
    }
    if (infoRes.data && infoRes.data.code === 200) {
      adminPermissionInfo.value = infoRes.data.data || null
      const codes = (adminPermissionInfo.value && adminPermissionInfo.value.permissionCodes) || []
      checkedCodes.value = codes.slice()
    } else {
      ElMessage.error((infoRes.data && infoRes.data.message) || '加载管理员权限失败')
      adminPermissionDialogVisible.value = false
    }
  }).catch(error => {
    if (!adminPermissionDialogVisible.value) return
    // 后端返回的 message 由拦截器抛出（success=false），这里直接展示
    ElMessage.error((error && error.message) || '加载权限数据失败')
    adminPermissionDialogVisible.value = false
  }).finally(() => {
    adminPermissionLoading.value = false
  })
}

// 全选
const handleCheckAllPermissions = () => {
  checkedCodes.value = allPermissionCodes.value.slice()
}

// 清空勾选
const handleClearCheckedPermissions = () => {
  checkedCodes.value = []
}

// 保存管理员权限分配（PUT /administrator/permissions，仅超级管理员可调用）
const handleSaveAdminPermissions = () => {
  if (!currentAdmin.value || isSuperAdminTarget.value) return
  adminPermissionSaving.value = true
  assignAdminPermissions({
    adminId: currentAdmin.value.id,
    permissionCodes: checkedCodes.value
  }).then(res => {
    if (res.data && res.data.code === 200) {
      ElMessage.success('权限分配保存成功')
      if (adminPermissionInfo.value) {
        adminPermissionInfo.value.configured = true
      }
      adminPermissionDialogVisible.value = false
    } else {
      ElMessage.error((res.data && res.data.message) || '权限保存失败')
    }
  }).catch(error => {
    ElMessage.error((error && error.message) || '权限保存失败')
  }).finally(() => {
    adminPermissionSaving.value = false
  })
}

// 恢复默认：清除子管理员权限配置（DELETE /administrator/permissions/{adminId}，恢复全部权限）
const handleResetAdminPermissions = () => {
  if (!currentAdmin.value || isSuperAdminTarget.value) return
  ElMessageBox.confirm(
    '确定恢复该管理员的默认权限吗？将清除已分配的权限配置，使其恢复为拥有全部权限（兼容旧行为）。',
    '恢复默认',
    {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    }
  ).then(() => {
    adminPermissionSaving.value = true
    resetAdminPermissions(currentAdmin.value.id).then(res => {
      if (res.data && res.data.code === 200) {
        ElMessage.success('已恢复默认权限（拥有全部权限）')
        // 重新加载最新权限配置，回填勾选状态
        adminPermissionInfo.value = null
        checkedCodes.value = []
        loadAdminPermissionData(currentAdmin.value)
      } else {
        ElMessage.error((res.data && res.data.message) || '恢复默认失败')
      }
    }).catch(error => {
      ElMessage.error((error && error.message) || '恢复默认失败')
    }).finally(() => {
      adminPermissionSaving.value = false
    })
  }).catch(() => { })
}

// 对话框关闭后清理状态
const handleAdminPermissionDialogClosed = () => {
  permissionCatalog.value = []
  checkedCodes.value = []
  adminPermissionInfo.value = null
}

// 重置密码（需求 4：短信验证码校验后重置，不再直接改库）
const handleResetPasswordSubmit = () => {
  passwordFormRef.value.validate(async (valid) => {
    if (!valid) return
    passwordSubmitting.value = true
    try {
      await resetAdminPasswordBySms({
        adminId: passwordForm.id,
        passwordType: passwordForm.passwordType,
        smsCode: passwordForm.smsCode,
        newPassword: passwordForm.password
      })
      ElMessage.success(passwordForm.passwordType === 'OPERATION' ? '操作密码重置成功' : '登录密码重置成功')
      passwordDialogVisible.value = false
      resetSmsCountdown()
    } catch (error) {
      ElMessage.error(error?.response?.data?.message || error.message || '密码重置失败')
    } finally {
      passwordSubmitting.value = false
    }
  })
}

// 分页相关
const handleSizeChange = (size) => {
  // 先改 ref 再请求：fetchAdminList() 读的是 pageSize/currentPage 的当前值
  pageSize.value = size
  // 每页条数变化后原页码可能越界（如第 3 页 + 每页 50 条 → 后端返回空页），回到第 1 页
  currentPage.value = 1
  fetchAdminList()
}

const handleCurrentChange = (page) => {
  currentPage.value = page
  fetchAdminList()
}
// 加载节点
const loadNode = (node, reslove) => {
  if (!node.parent) return false
  console.log('node==>', node)
  const parentId = node.level === 0 ? null : node.data.id
  console.log('父级id=>', parentId)
  getDeptFromId(parentId).then(res => {
    console.log(res)
    if (res.status === 200) {
      reslove(res.data.content.map(item => ({
        ...item,
        label: item.label || item.name
      })))
    }
  })

}

const handleNodeClick = (data) => {
  selectLabel.value = data.label || data.name
  selectValue.value = data.id

  console.log('select-value', selectValue.value)
}

const fetchJobs = () => {
  /*getJob().then(res => {
    jobs.value = res.data.content
  })*/
}

// ==================== 管理端登录时长（可编辑，需求48） ====================
// 背景（甲方原话："管理端登录时效改成永久 + 管理端配置自己登录时长也显示出来，
// 我看每次隔一会访问管理端还是需要重新登录"）：
//   · "隔一会就要重新登录"的真因是**前端自己算过期**——store 里曾硬编码
//     expirationTime = 12 * 60 * 60 * 1000（12 小时），App.vue 启动时一旦判定"过期"就
//     CLEAR_LOGIN_STATE 并跳 /login，把后端签发的 100 年 token 提前掐断。
//     该硬编码已在 src/store/index.js 删除（改按后端口径：token 的 exp / 后端下发字段），
//     现在前端**不做本地时长判定**，登录态是否失效只由后端 401 决定（src/utils/request.js）。
//   · 本页负责"能配置 + 能看见"：写 system_config.admin_login_expire_ms（后端唯一读取的键），
//     并显示当前生效值 + 来源（数据库 / jar 内置 yml）。
// 口径与后端完全一致（后端唯一解析入口 JwtUtil.resolveAdminLoginExpireMs()，未新增任何后端接口）：
//   0 或 -1 = 永久 = 100 年；正整数 = 毫秒；<60000ms 或非数字 → 后端忽略并回落 yml。
// 生效时机：时长在**签发 token 那一刻**写进 JWT 的 exp → 保存后即时生效（写接口会清掉
// system_config 读缓存），但只对之后新登录签发 token 生效，不改也不踢已登录用户。
const store = useStore()
const tokenExpireInfo = computed(() => store.getters.tokenExpireInfo)

const MINUTE = 60 * 1000
const HOUR = 60 * MINUTE
const DAY = 24 * HOUR
const YEAR = 365 * DAY

/** DB 里读到的原始配置行（null = DB 没这一行，后端走 yml） */
const loginDurationRawRow = ref(null) // { exists: boolean, raw: string }
const loginDurationLoadError = ref('')
const savingLoginDuration = ref(false)

/** 编辑态：permanent | custom */
const loginDurationMode = ref('permanent')
const loginDurationAmount = ref(30)
const loginDurationUnit = ref('day')

/** 与后端一致的可输入上限（100 年以内按具体数值；超过 100 年请直接选「永久」） */
const loginDurationMaxAmount = computed(() => (loginDurationUnit.value === 'day' ? 36500 : 876000))

/** 把"库里的原始值"归一化成 { permanent: boolean, ms: number }；非法返回 null */
const parseStoredLoginDuration = (raw) => {
  if (raw === null || raw === undefined || String(raw).trim() === '') return null
  const text = String(raw).trim()
  if (!/^-?\d+$/.test(text)) return null
  const value = Number(text)
  if (!Number.isFinite(value)) return null
  // 0 / -1 = 永久（与后端 JwtUtil.parseConfiguredAdminLoginExpireMs 完全一致）
  if (value === 0 || value === -1) return { permanent: true, ms: ADMIN_LOGIN_DURATION_PERMANENT_MS }
  if (value < ADMIN_LOGIN_DURATION_MIN_MS) return null // 后端会忽略该值并回落 yml
  return { permanent: false, ms: value }
}

/** 当前**实际生效**口径：DB 有合法值就用 DB，否则用 jar 内置 yml（jwt.admin-expiration） */
const effectiveLoginDuration = computed(() => {
  const row = loginDurationRawRow.value
  if (row && row.exists) {
    const parsed = parseStoredLoginDuration(row.raw)
    if (parsed) {
      return { source: ADMIN_LOGIN_DURATION_SOURCE_DB, permanent: parsed.permanent, ms: parsed.ms, raw: String(row.raw).trim() }
    }
  }
  return {
    source: ADMIN_LOGIN_DURATION_SOURCE_YML,
    permanent: true,
    ms: ADMIN_LOGIN_DURATION_YML_FALLBACK_MS,
    raw: String(ADMIN_LOGIN_DURATION_YML_FALLBACK_MS)
  }
})

/** 毫秒 → 人类可读时长；非法值或小于 1 分钟一律返回 ''（按"读不到"处理） */
const formatLoginDuration = (ms) => {
  const value = Number(ms)
  if (!Number.isFinite(value) || value < MINUTE) return ''
  // >= 10 年按"永久"表述，避免把 100 年写成"36500 天"
  if (value >= 3650 * DAY) return `永久（约 ${Math.round(value / YEAR)} 年，${value} 毫秒）`
  if (value >= DAY) return `${Math.round(value / DAY)} 天`
  if (value >= HOUR) return `${Math.round(value / HOUR)} 小时`
  return `${Math.round(value / MINUTE)} 分钟`
}

const loginDurationText = computed(() => {
  const effective = effectiveLoginDuration.value
  const text = formatLoginDuration(effective.ms)
  if (text) return text
  // 极端兜底：DB 里是个后端会忽略的非法值 → 说明实际回落 yml
  const info = tokenExpireInfo.value
  if (info && info.known && info.durationMs > 0) return formatLoginDuration(info.durationMs)
  return '由后端 token 决定'
})

const loginDurationSourceLabel = computed(() =>
  effectiveLoginDuration.value.source === ADMIN_LOGIN_DURATION_SOURCE_DB ? '来源：数据库' : '来源：内置 yml'
)

const loginDurationSourceTagType = computed(() =>
  effectiveLoginDuration.value.source === ADMIN_LOGIN_DURATION_SOURCE_DB ? 'success' : 'info'
)

const loginDurationSourceText = computed(() => {
  const effective = effectiveLoginDuration.value
  const row = loginDurationRawRow.value
  const parts = []
  if (effective.source === ADMIN_LOGIN_DURATION_SOURCE_DB) {
    parts.push(`来源：数据库 system_config.admin_login_expire_ms = ${effective.raw}（毫秒；0 / -1 = 永久）`)
  } else if (row && row.exists) {
    // DB 有行但值非法 → 后端会忽略并回落 yml，必须如实说明，避免"改了没生效"的错觉
    parts.push(`数据库里的 admin_login_expire_ms = ${JSON.stringify(row.raw)} 不是有效值（需为 0 / -1 或 ≥60000 的整数毫秒），后端已忽略并回落到内置 yml，当前生效值来自 yml`)
  } else {
    parts.push(`来源：jar 内置 application.yml 的 jwt.admin-expiration = ${ADMIN_LOGIN_DURATION_YML_FALLBACK_MS}（毫秒，100 年 = 永久）；数据库里还没有 admin_login_expire_ms 这一行，保存后会写入该行`)
  }
  if (loginDurationLoadError.value) {
    parts.push(`（读取配置接口异常：${loginDurationLoadError.value}，当前展示的是后端默认口径）`)
  }
  const info = tokenExpireInfo.value
  if (info && info.known && info.expireAt) {
    parts.push(`当前登录 token 的过期时间：${new Date(info.expireAt).toLocaleString()}（该时间在登录签发时就已固定，改配置不会改变它）`)
  }
  parts.push('生效规则：保存后即时生效，但只对之后新登录签发的 token 生效；前端不做本地过期判定，登录态是否失效由后端 401 决定。')
  return parts.join(' ')
})

/** 输入 → 毫秒；返回 null 表示校验不通过（调用方给提示） */
const buildLoginDurationMsFromInput = () => {
  const amount = Number(loginDurationAmount.value)
  if (!Number.isFinite(amount) || !Number.isInteger(amount) || amount <= 0) {
    return { error: '请输入大于 0 的整数时长' }
  }
  const unitMs = loginDurationUnit.value === 'day' ? DAY : HOUR
  const ms = amount * unitMs
  if (!Number.isFinite(ms) || ms < ADMIN_LOGIN_DURATION_MIN_MS) {
    return { error: '时长太小：后端最小生效单位是 1 分钟（小于 60000 毫秒的值会被后端忽略）' }
  }
  if (ms > ADMIN_LOGIN_DURATION_PERMANENT_MS) {
    return { error: `时长过大：最长支持 100 年（${ADMIN_LOGIN_DURATION_PERMANENT_MS} 毫秒）。需要更久请直接选「永久」` }
  }
  return { ms }
}

/** 自定义输入的可读预览 */
const loginDurationPreviewText = computed(() => {
  const built = buildLoginDurationMsFromInput()
  if (built.error) return built.error
  return `${formatLoginDuration(built.ms)}`
})

const handleLoginDurationModeChange = (mode) => {
  if (mode === 'custom') {
    // 从"当前生效值"回填输入框，减少手算
    const effective = effectiveLoginDuration.value
    if (!effective.permanent && effective.ms >= HOUR) {
      if (effective.ms % DAY === 0) {
        loginDurationUnit.value = 'day'
        loginDurationAmount.value = effective.ms / DAY
      } else {
        loginDurationUnit.value = 'hour'
        loginDurationAmount.value = Math.max(1, Math.round(effective.ms / HOUR))
      }
    }
  }
}

const fetchLoginDurationConfig = () => {
  return fetchAdminLoginDurationConfigRaw().then(result => {
    loginDurationRawRow.value = result
    loginDurationLoadError.value = result.error || ''
    // 编辑态初值跟随当前生效值
    const effective = effectiveLoginDuration.value
    if (effective.permanent) {
      loginDurationMode.value = 'permanent'
    } else {
      loginDurationMode.value = 'custom'
      if (effective.ms % DAY === 0) {
        loginDurationUnit.value = 'day'
        loginDurationAmount.value = effective.ms / DAY
      } else {
        loginDurationUnit.value = 'hour'
        loginDurationAmount.value = Math.max(1, Math.round(effective.ms / HOUR))
      }
    }
    return result
  })
}

/** 保存（复用一个函数：立即生效只对之后新登录生效，保存成功后必须提示重新登录才带上新时长） */
const saveLoginDuration = (ms, successWord) => {
  savingLoginDuration.value = true
  return updateAdminLoginDurationConfig(ms)
    .then(() => {
      // 重新读一次，确保页面显示的是**库里真实的当前值**（而不是本地乐观值）
      return fetchLoginDurationConfig().then(() => {
        ElMessage.success(`${successWord}，已立即生效（对之后新登录签发的 token 生效，当前已登录的 session 请重新登录后带上新时长）`)
      })
    })
    .catch(error => {
      ElMessage.error(`保存失败：${(error && error.message) || '未知错误'}`)
    })
    .finally(() => {
      savingLoginDuration.value = false
    })
}

const handleSaveLoginDuration = () => {
  if (loginDurationMode.value === 'permanent') {
    return saveLoginDuration(ADMIN_LOGIN_DURATION_PERMANENT_VALUE, '已设为永久登录')
  }
  const built = buildLoginDurationMsFromInput()
  if (built.error) {
    ElMessage.warning(built.error)
    return Promise.resolve()
  }
  return saveLoginDuration(built.ms, `已设为 ${formatLoginDuration(built.ms)}`)
}

const handleSaveLoginDurationPermanent = () => {
  loginDurationMode.value = 'permanent'
  return saveLoginDuration(ADMIN_LOGIN_DURATION_PERMANENT_VALUE, '已设为永久登录')
}

// 组件挂载时初始化数据
onMounted(() => {
  fetchAdminList()
  fetchRoleList()
  fetchAllRoles()
  fetchJobs()
  fetchLoginDurationConfig()
})
</script>

<style lang="scss" scoped>
.admin-container {
  padding: 20px;

  .admin-card {
    margin-bottom: 20px;

    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
    .button-group {
      display: flex;
      align-items: center;
      gap: 5px; /* 使用gap属性控制按钮间距 */
    }
  }

  .pagination-container {
    margin-top: 20px;
    display: flex;
    justify-content: center;
  }

  /* 管理端登录时长（可编辑区域，位于管理员列表上方，不改表格布局） */
  .admin-login-duration {
    margin-bottom: 16px;

    .admin-login-duration-tag {
      margin-left: 8px;
      vertical-align: middle;
    }

    .admin-login-duration-source {
      font-size: 12px;
      line-height: 1.6;
      word-break: break-all;
    }

    .admin-login-duration-form {
      margin-top: 10px;

      .admin-login-duration-inputs {
        margin-top: 8px;
        display: flex;
        align-items: center;
        flex-wrap: wrap;
      }

      .admin-login-duration-hint {
        margin-left: 8px;
        font-size: 12px;
        color: #909399;
      }

      .admin-login-duration-buttons {
        margin-top: 8px;
      }
    }

    .admin-login-duration-note {
      margin-top: 10px;
      font-size: 12px;
      line-height: 1.6;
      color: #909399;

      code {
        padding: 0 4px;
        background: rgba(0, 0, 0, 0.05);
        border-radius: 3px;
      }
    }
  }

  .permission-title {
    margin-bottom: 20px;
    font-size: 16px;
    font-weight: bold;
  }

  .permission-tag {
    margin-left: 8px;
  }

  /* 管理员权限分配对话框 */
  .admin-permission-body {
    position: relative;
    min-height: 120px;
    max-height: 52vh;
    overflow-y: auto;
    padding-right: 4px;
  }

  .admin-permission-alert {
    margin-bottom: 12px;
  }

  .admin-permission-toolbar {
    display: flex;
    align-items: center;
    margin-bottom: 12px;

    .admin-permission-checked-count {
      margin-left: auto;
      font-size: 13px;
      color: #909399;
    }
  }

  .admin-permission-group-card {
    margin-bottom: 12px;

    &:last-child {
      margin-bottom: 0;
    }

    :deep(.el-card__header) {
      padding: 8px 14px;
    }

    :deep(.el-card__body) {
      padding: 14px;
    }
  }

  .admin-permission-group-title {
    font-weight: bold;
    font-size: 14px;
  }

  .admin-permission-checkbox-group {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
  }
}

.el-select-dropdown__item {
  height: auto !important;
  padding: 0 !important;
  overflow: visible !important;
}

/* 控制 el-tree 区域滚动和大小 */
.custom-tree {
  max-height: 300px;
  overflow-y: auto;
  padding: 10px;
}
</style>
