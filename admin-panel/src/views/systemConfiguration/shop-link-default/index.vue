<template>
  <div class="shop-link-default-container">
    <el-alert
      type="info"
      :closable="false"
      show-icon
      title="商家自己设置的值优先；商家未设置时，客户打开相册网址链接将使用这里的默认值"
      style="margin-bottom: 16px"
    >
      <template #default>
        这里的 4 项默认值用于 App / 小程序「相册网址」分享链接被客户打开时浏览器所展示的
        标签页标题、关键词、描述与标签页图标（favicon）。商家在「相册网址」页自行填写后，以商家填写的为准。
      </template>
    </el-alert>

    <el-card v-loading="loading">
      <template #header>
        <div class="card-header">
          <span>相册网址链接设置</span>
          <el-button :disabled="saving" @click="loadConfig">刷新</el-button>
        </div>
      </template>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="120px">
        <el-form-item label="默认标题" prop="shop_link_default_title">
          <div class="field-line">
            <el-input
              v-model="form.shop_link_default_title"
              class="field-input"
              maxlength="60"
              show-word-limit
              clearable
              placeholder="商家未设置时使用此默认值，如：我的相册"
            />
            <el-button
              type="danger"
              plain
              :disabled="saving || loading || resettingKey === 'shop_link_default_title'"
              :loading="resettingKey === 'shop_link_default_title'"
              @click="handleResetItem('shop_link_default_title')"
            >恢复默认</el-button>
          </div>
          <div class="form-tip">
            生效位置：客户打开相册网址链接时浏览器标签页的标题（title），最多 60 个字符。
          </div>
        </el-form-item>

        <el-form-item label="默认关键词" prop="shop_link_default_keywords">
          <div class="field-line">
            <el-input
              v-model="form.shop_link_default_keywords"
              class="field-input"
              maxlength="100"
              show-word-limit
              clearable
              placeholder="商家未设置时使用此默认值，多个关键词用英文逗号分隔"
            />
            <el-button
              type="danger"
              plain
              :disabled="saving || loading || resettingKey === 'shop_link_default_keywords'"
              :loading="resettingKey === 'shop_link_default_keywords'"
              @click="handleResetItem('shop_link_default_keywords')"
            >恢复默认</el-button>
          </div>
          <div class="form-tip">
            生效位置：客户打开相册网址链接时浏览器读取的 keywords 元信息（关键词 meta），最多 100 个字符。
          </div>
        </el-form-item>

        <el-form-item label="默认描述" prop="shop_link_default_description">
          <div class="field-line">
            <el-input
              v-model="form.shop_link_default_description"
              class="field-input"
              type="textarea"
              :rows="4"
              maxlength="200"
              show-word-limit
              clearable
              placeholder="商家未设置时使用此默认值，如：查看我的相册照片与作品"
            />
            <el-button
              type="danger"
              plain
              :disabled="saving || loading || resettingKey === 'shop_link_default_description'"
              :loading="resettingKey === 'shop_link_default_description'"
              @click="handleResetItem('shop_link_default_description')"
            >恢复默认</el-button>
          </div>
          <div class="form-tip">
            生效位置：客户打开相册网址链接时浏览器的描述（description）元信息，也会作为分享摘要，最多 200 个字符。
          </div>
        </el-form-item>

        <el-form-item label="默认图标" prop="shop_link_default_icon">
          <div class="icon-row">
            <el-upload
              class="avatar-uploader"
              :http-request="customUpload"
              :show-file-list="false"
              :before-upload="beforeAvatarUpload"
              accept="image/*"
              name="file"
            >
              <el-image
                v-if="previewIconUrl"
                :src="previewIconUrl"
                :preview-src-list="[previewIconUrl]"
                fit="contain"
                class="avatar"
              >
                <template #error>
                  <div class="image-error">图标加载失败</div>
                </template>
              </el-image>
              <el-icon v-else class="avatar-uploader-icon"><Plus /></el-icon>
            </el-upload>

            <div class="icon-fields">
              <div class="field-line">
                <el-input
                  v-model="form.shop_link_default_icon"
                  class="field-input"
                  maxlength="500"
                  show-word-limit
                  clearable
                  placeholder="商家未设置时使用此默认值，请填写图片 URL（.ico/.png/.svg 均可）"
                />
                <el-button
                  type="danger"
                  plain
                  :disabled="saving || loading || resettingKey === 'shop_link_default_icon'"
                  :loading="resettingKey === 'shop_link_default_icon'"
                  @click="handleResetItem('shop_link_default_icon')"
                >恢复默认</el-button>
              </div>
              <div class="form-tip">
                生效位置：客户打开相册网址链接时浏览器标签页的图标（favicon，图片 URL），最多 500 个字符。<br />
                可直接填写图片 URL（主方式），也可以点击左侧方框上传图片（复用管理端图片上传接口，需要上传服务可用）。
              </div>
            </div>
          </div>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="saving" :disabled="loading" @click="handleSave">
            保存设置
          </el-button>
          <el-button :disabled="saving" @click="loadConfig">重置修改</el-button>
          <span class="form-tip save-tip">4 项一次性提交保存，留空表示不设置该默认值</span>
        </el-form-item>
      </el-form>
    </el-card>

    <el-card v-loading="buttonLoading" style="margin-top: 16px">
      <template #header>
        <div class="card-header">
          <span>访客按钮登录设置（平台默认）</span>
        </div>
      </template>

      <el-form
        ref="buttonFormRef"
        :model="buttonForm"
        :rules="buttonRules"
        label-width="120px"
      >
        <el-form-item label="登录模式" prop="shop_link_button_login_mode">
          <el-radio-group v-model="buttonForm.shop_link_button_login_mode">
            <el-radio :value="SHOP_LINK_BUTTON_LOGIN_MODE_REQUIRED">1 = 需要登录</el-radio>
            <el-radio :value="SHOP_LINK_BUTTON_LOGIN_MODE_JUMP_APP">2 = 跳转小程序对应界面</el-radio>
          </el-radio-group>
          <div class="form-tip">
            这里配置的是平台默认值，未单独设置的小程序店铺会沿用本设置；<br />
            1 = 客户以访客身份点下方按钮时弹登录引导（默认）；<br />
            2 = 客户点下方按钮时跳转到小程序对应界面（手机 H5 会尝试唤起微信小程序，失败/桌面端回退登录引导）。
          </div>
        </el-form-item>

        <el-form-item label="小程序 AppID" prop="shop_link_button_jump_appid">
          <div class="field-line">
            <el-input
              v-model="buttonForm.shop_link_button_jump_appid"
              class="field-input"
              maxlength="64"
              clearable
              :placeholder="'留空使用默认值 ' + SHOP_LINK_BUTTON_DEFAULT_APPID"
            />
          </div>
          <div class="form-tip">
            生效位置：模式2 跳转的目标小程序 AppID，留空表示使用默认值 {{ SHOP_LINK_BUTTON_DEFAULT_APPID }}。
          </div>
        </el-form-item>

        <el-form-item
          v-for="item in SHOP_LINK_BUTTON_ACTIONS"
          :key="item.action"
          :label="item.label"
          :prop="item.action"
        >
          <div class="field-line">
            <el-input
              v-model="buttonForm[item.action]"
              class="field-input"
              maxlength="500"
              clearable
              :placeholder="'留空使用默认值 ' + SHOP_LINK_BUTTON_JUMP_PATH_DEFAULTS[item.action]"
            />
          </div>
          <div class="form-tip">
            生效位置：模式2 下「{{ item.label }}」按钮跳转的小程序页面路径，须以 / 开头（留空表示使用默认路径）。
          </div>
        </el-form-item>

        <el-form-item>
          <el-button
            type="primary"
            :loading="buttonSaving"
            :disabled="buttonLoading"
            @click="handleButtonSave"
          >
            保存设置
          </el-button>
          <el-button :disabled="buttonSaving" @click="loadButtonConfig">重置修改</el-button>
          <el-button
            type="danger"
            plain
            :disabled="buttonSaving || buttonLoading || buttonResetting"
            :loading="buttonResetting"
            @click="handleButtonReset"
          >恢复默认</el-button>
          <span class="form-tip save-tip">
            3 项一次性提交保存，留空表示使用内置默认（模式1 / 默认 AppID / 内置默认路径）
          </span>
        </el-form-item>
      </el-form>
    </el-card>

    <!-- 需求11.1-28：链接店铺「风格2」品牌筛选列表（一行一个品牌名） -->
    <el-card v-loading="brandLoading" style="margin-top: 16px">
      <template #header>
        <div class="card-header">
          <span>品牌筛选列表</span>
        </div>
      </template>

      <el-form ref="brandFormRef" :model="brandForm" label-width="120px">
        <el-form-item label="品牌名列表" prop="shop_brand_list">
          <div class="field-line">
            <el-input
              v-model="brandForm.shop_brand_list"
              class="field-input"
              type="textarea"
              :rows="10"
              placeholder="一行一个品牌名，例如：&#10;PUMA/彪马&#10;Mizuno/美津浓"
            />
          </div>
          <div class="form-tip">
            生效位置：链接店铺「风格2」页面的品牌筛选栏（客户选中品牌后，按「商品名包含品牌名」筛选商品）。<br />
            一行一个品牌名，保存时按行顺序转成 JSON 数组写入 system_config.shop_brand_list；留空保存表示清空（前端将不显示品牌栏）。
          </div>
        </el-form-item>

        <el-form-item>
          <el-button
            type="primary"
            :loading="brandSaving"
            :disabled="brandLoading"
            @click="handleBrandSave"
          >
            保存设置
          </el-button>
          <el-button :disabled="brandSaving" @click="loadBrandConfig">重置修改</el-button>
          <span class="form-tip save-tip">按行顺序保存，留空表示清空（不显示品牌栏）</span>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import {
  SHOP_LINK_DEFAULT_CONFIG_ITEMS,
  SHOP_LINK_BUTTON_ACTIONS,
  SHOP_LINK_BUTTON_DEFAULT_APPID,
  SHOP_LINK_BUTTON_JUMP_PATH_DEFAULTS,
  SHOP_LINK_BUTTON_LOGIN_MODE_JUMP_APP,
  SHOP_LINK_BUTTON_LOGIN_MODE_REQUIRED,
  getShopLinkDefaultConfig,
  getShopLinkButtonLoginConfig,
  getShopBrandListConfig,
  updateShopLinkDefaultConfig,
  updateShopLinkButtonLoginConfig,
  updateShopBrandListConfig,
  upLoadImg
} from '@/api/index'
import { resolveAssetUrl } from '@/utils'

const formRef = ref(null)
const loading = ref(false)
const saving = ref(false)
const resettingKey = ref('')

// 4 个配置键（与后端 system_config 表的键一一对应）
const form = reactive({
  shop_link_default_title: '',
  shop_link_default_keywords: '',
  shop_link_default_description: '',
  shop_link_default_icon: ''
})

// ---- 需求11.1-26：访客按钮登录设置（3 个配置键）----
const buttonFormRef = ref(null)
const buttonLoading = ref(false)
const buttonSaving = ref(false)
const buttonResetting = ref(false)

// 模式 + AppID + 每个按钮一行路径（action 作为表单字段名，留空表示使用内置默认）
const buttonForm = reactive({
  shop_link_button_login_mode: SHOP_LINK_BUTTON_LOGIN_MODE_REQUIRED,
  shop_link_button_jump_appid: ''
})
SHOP_LINK_BUTTON_ACTIONS.forEach(item => {
  buttonForm[item.action] = ''
})

const CONFIG_ITEM_MAP = SHOP_LINK_DEFAULT_CONFIG_ITEMS.reduce((map, item) => {
  map[item.configKey] = item
  return map
}, {})

const previewIconUrl = computed(() => resolveAssetUrl(form.shop_link_default_icon))

// 图标项：允许 http(s) 外链、站内绝对/相对路径、data:image，留空表示无默认图标
function validateIconUrl(rule, value, callback) {
  const url = (value || '').trim()
  if (!url) {
    callback()
    return
  }
  if (!/^(https?:\/\/|\/|\.\/|data:image\/)/i.test(url)) {
    callback(new Error('请填写完整的图片 URL（http:// 或 https:// 开头），或上传图片'))
    return
  }
  callback()
}

const rules = {
  shop_link_default_icon: [{ validator: validateIconUrl, trigger: 'blur' }]
}

// 按钮跳转路径：必须以 / 开头（留空 = 使用内置默认路径）
function validateJumpPath(rule, value, callback) {
  const path = (value || '').trim()
  if (!path) {
    callback()
    return
  }
  if (!path.startsWith('/')) {
    callback(new Error('路径必须以 / 开头，例如 /pages/index/index；留空表示使用默认路径'))
    return
  }
  callback()
}

const buttonRules = {
  shop_link_button_login_mode: [{ required: true, message: '请选择登录模式', trigger: 'change' }]
}
SHOP_LINK_BUTTON_ACTIONS.forEach(item => {
  buttonRules[item.action] = [{ validator: validateJumpPath, trigger: 'blur' }]
})

// ---- 需求11.1-28：链接店铺「风格2」品牌筛选列表（1 个配置键，一行一个品牌名）----
const brandFormRef = ref(null)
const brandLoading = ref(false)
const brandSaving = ref(false)

const brandForm = reactive({
  shop_brand_list: ''
})

// 把 system_config 里的 JSON 数组转成「一行一个品牌名」的文本。
// 兼容两种写法：["PUMA/彪马"] 与 [{"name":"PUMA/彪马","sort":0}]（后端两种都读）。
function parseBrandListConfig(raw) {
  const text = (raw || '').trim()
  if (!text) return ''
  let parsed
  try {
    parsed = JSON.parse(text)
  } catch (error) {
    console.warn('[品牌筛选列表] 配置不是合法 JSON，已按空值处理：', error)
    return ''
  }
  if (!Array.isArray(parsed)) return ''
  return parsed
    .map(item => {
      if (typeof item === 'string') return item.trim()
      if (item && typeof item === 'object' && typeof item.name === 'string') return item.name.trim()
      return ''
    })
    .filter(name => !!name)
    .join('\n')
}

// 文本 → JSON 数组：按行切分、去首尾空白、丢弃空行、保持行顺序。
// 全部为空则返回空串 = 清空该配置（前端拿到空数组就不渲染品牌栏）。
function serializeBrandListConfig(text) {
  const names = String(text || '')
    .split(/\r?\n/)
    .map(line => line.trim())
    .filter(name => !!name)
  return names.length ? JSON.stringify(names) : ''
}

// 加载品牌筛选列表（1 个键）
async function loadBrandConfig() {
  brandLoading.value = true
  try {
    const raw = await getShopBrandListConfig()
    brandForm.shop_brand_list = parseBrandListConfig(raw)
  } catch (error) {
    brandForm.shop_brand_list = ''
    console.warn('[品牌筛选列表] 加载配置失败，已按空值处理：', error)
  } finally {
    brandLoading.value = false
  }
}

// 保存品牌筛选列表：转成 JSON 数组写 system_config.shop_brand_list
async function handleBrandSave() {
  if (brandSaving.value) return

  brandSaving.value = true
  try {
    const res = await updateShopBrandListConfig(serializeBrandListConfig(brandForm.shop_brand_list))
    const body = res && res.data
    if (body && body.code !== undefined && body.code !== 200) {
      ElMessage.error(body.message || '保存失败')
      return
    }
    ElMessage.success('保存成功')
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    brandSaving.value = false
  }
}

async function loadConfig() {
  loading.value = true
  try {
    // getShopLinkDefaultConfig 内部对 4 个键使用 Promise.all 并发读取，
    // 单个键失败时按空值兜底并打印控制台告警
    const values = await getShopLinkDefaultConfig()
    Object.keys(form).forEach(key => {
      const value = values[key]
      form[key] = value === null || value === undefined ? '' : String(value)
    })
  } catch (error) {
    // 极端异常兜底：保持空值，不影响整页渲染
    Object.keys(form).forEach(key => { form[key] = '' })
    console.warn('[相册网址链接设置] 加载默认值失败，已按空值处理：', error)
  } finally {
    loading.value = false
  }

  // 需求11.1-26：同一页面的「访客按钮登录设置」跟随刷新
  await loadButtonConfig()

  // 需求11.1-28：同一页面的「品牌筛选列表」跟随刷新
  await loadBrandConfig()
}

// 解析 paths 配置（JSON 对象 action → 路径）；非法 JSON 按未配置处理，不阻断页面
function parseJumpPathsConfig(raw) {
  const text = (raw || '').trim()
  if (!text) return {}
  try {
    const parsed = JSON.parse(text)
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? parsed : {}
  } catch (error) {
    console.warn('[访客按钮登录设置] 跳转路径配置不是合法 JSON，已按未配置处理：', error)
    return {}
  }
}

// 加载访客按钮登录设置（3 个键）
async function loadButtonConfig() {
  buttonLoading.value = true
  try {
    const values = await getShopLinkButtonLoginConfig()
    const mode = String(values.shop_link_button_login_mode || '').trim()
    buttonForm.shop_link_button_login_mode =
      mode === SHOP_LINK_BUTTON_LOGIN_MODE_JUMP_APP
        ? SHOP_LINK_BUTTON_LOGIN_MODE_JUMP_APP
        : SHOP_LINK_BUTTON_LOGIN_MODE_REQUIRED
    buttonForm.shop_link_button_jump_appid = String(values.shop_link_button_jump_appid || '')
    const paths = parseJumpPathsConfig(values.shop_link_button_jump_paths)
    SHOP_LINK_BUTTON_ACTIONS.forEach(item => {
      const path = paths[item.action]
      buttonForm[item.action] = path === null || path === undefined ? '' : String(path)
    })
  } catch (error) {
    resetButtonForm()
    console.warn('[访客按钮登录设置] 加载配置失败，已按默认值处理：', error)
  } finally {
    buttonLoading.value = false
  }
}

// 重置为「模式1 + 空 AppID + 空路径」（留空 = 使用后端内置默认）
function resetButtonForm() {
  buttonForm.shop_link_button_login_mode = SHOP_LINK_BUTTON_LOGIN_MODE_REQUIRED
  buttonForm.shop_link_button_jump_appid = ''
  SHOP_LINK_BUTTON_ACTIONS.forEach(item => {
    buttonForm[item.action] = ''
  })
}

// 一次提交 3 项（paths 序列化为 JSON 对象；全为空则提交空串 = 使用内置默认路径）
async function handleButtonSave() {
  if (buttonSaving.value) return

  try {
    await buttonFormRef.value.validate()
  } catch (e) {
    return
  }

  const jumpPaths = {}
  SHOP_LINK_BUTTON_ACTIONS.forEach(item => {
    const path = (buttonForm[item.action] || '').trim()
    if (path) jumpPaths[item.action] = path
  })

  buttonSaving.value = true
  try {
    const res = await updateShopLinkButtonLoginConfig({
      shop_link_button_login_mode: buttonForm.shop_link_button_login_mode,
      shop_link_button_jump_appid: buttonForm.shop_link_button_jump_appid.trim(),
      shop_link_button_jump_paths: Object.keys(jumpPaths).length ? JSON.stringify(jumpPaths) : ''
    })
    const body = res && res.data
    if (body && body.code !== undefined && body.code !== 200) {
      ElMessage.error(body.message || '保存失败')
      return
    }
    ElMessage.success('保存成功')
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    buttonSaving.value = false
  }
}

// 恢复默认：3 项一起提交空串（清空 = 后端使用内置默认：模式1 / 默认 AppID / 内置默认路径）
async function handleButtonReset() {
  try {
    await ElMessageBox.confirm(
      '确定将「访客按钮登录设置」恢复为默认吗？恢复后：登录模式 = 需要登录，AppID 与各按钮路径使用内置默认值。',
      '恢复默认',
      {
        confirmButtonText: '确定恢复',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )
  } catch (e) {
    return
  }

  buttonResetting.value = true
  try {
    const res = await updateShopLinkButtonLoginConfig({
      shop_link_button_login_mode: '',
      shop_link_button_jump_appid: '',
      shop_link_button_jump_paths: ''
    })
    const body = res && res.data
    if (body && body.code !== undefined && body.code !== 200) {
      ElMessage.error(body.message || '恢复默认失败')
      return
    }
    resetButtonForm()
    ElMessage.success('已恢复为默认（清空）')
  } catch (error) {
    ElMessage.error(error.message || '恢复默认失败')
  } finally {
    buttonResetting.value = false
  }
}

// 一次提交 4 项：数组批量 batch-update（upsert 语义）
async function handleSave() {
  if (saving.value) return

  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }

  saving.value = true
  try {
    const res = await updateShopLinkDefaultConfig({
      shop_link_default_title: form.shop_link_default_title.trim(),
      shop_link_default_keywords: form.shop_link_default_keywords.trim(),
      shop_link_default_description: form.shop_link_default_description.trim(),
      shop_link_default_icon: form.shop_link_default_icon.trim()
    })
    const body = res && res.data
    if (body && body.code !== undefined && body.code !== 200) {
      ElMessage.error(body.message || '保存失败')
      return
    }
    ElMessage.success('保存成功')
  } catch (error) {
    ElMessage.error(error.message || '保存失败')
  } finally {
    saving.value = false
  }
}

// 恢复默认/清空：把该项提交为空字符串（后端按空串处理 = 无默认值）
async function handleResetItem(configKey) {
  const item = CONFIG_ITEM_MAP[configKey] || {}
  try {
    await ElMessageBox.confirm(
      `确定将「${item.label || configKey}」恢复为默认（清空）吗？清空后，商家未设置时客户打开相册网址链接将不再展示该项默认值。`,
      '恢复默认',
      {
        confirmButtonText: '确定清空',
        cancelButtonText: '取消',
        type: 'warning'
      }
    )
  } catch (e) {
    return
  }

  resettingKey.value = configKey
  try {
    const res = await updateShopLinkDefaultConfig({ [configKey]: '' })
    const body = res && res.data
    if (body && body.code !== undefined && body.code !== 200) {
      ElMessage.error(body.message || '恢复默认失败')
      return
    }
    form[configKey] = ''
    ElMessage.success('已恢复为默认（清空）')
  } catch (error) {
    ElMessage.error(error.message || '恢复默认失败')
  } finally {
    resettingKey.value = ''
  }
}

// 上传图标：复用管理端图片上传接口（/local-file/upload/dtot）
async function customUpload(options) {
  const formData = new FormData()
  formData.append('file', options.file)
  formData.append('path', 'shop-link-default')

  try {
    const response = await upLoadImg(formData)
    const body = response?.data
    const data = body?.data || {}
    if (body && body.code === 200) {
      form.shop_link_default_icon = data.fileUrl || data.url || data.filePath || ''
      // 上传成功后清掉手填 URL 可能留下的校验提示
      formRef.value?.clearValidate('shop_link_default_icon')
      ElMessage.success('上传成功')
      options.onSuccess?.(body)
      return response
    }
    const errorMessage = body?.message || '上传失败'
    options.onError?.(new Error(errorMessage))
    ElMessage.error(errorMessage)
    return Promise.reject(new Error(errorMessage))
  } catch (error) {
    console.error('相册网址链接默认图标上传失败:', error)
    options.onError?.(error)
    ElMessage.error(error.message || '上传失败，请检查网络或图片权限')
    return Promise.reject(error)
  }
}

function beforeAvatarUpload(file) {
  const isImage = /^image\//.test(file.type || '')
  if (!isImage) {
    ElMessage.error('只能上传图片文件（建议 .ico/.png/.svg）')
    return false
  }
  const isLt2M = file.size / 1024 / 1024 < 2
  if (!isLt2M) {
    ElMessage.error('上传图片大小不能超过 2MB!')
  }
  return isLt2M
}

onMounted(() => {
  loadConfig()
})
</script>

<style scoped lang="scss">
.shop-link-default-container {
  padding: 20px;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.field-line {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;

  .field-input {
    flex: 1;
    min-width: 260px;
  }
}

.icon-row {
  display: flex;
  align-items: flex-start;
  gap: 16px;
  width: 100%;
}

.icon-fields {
  flex: 1;
  min-width: 320px;
}

.avatar-uploader .avatar {
  width: 96px;
  height: 96px;
  display: block;
  background: #f5f7fa;
  border: 1px dashed #d9d9d9;
  border-radius: 8px;
  padding: 4px;
  cursor: pointer;
}

.avatar-uploader-icon {
  font-size: 28px;
  color: #8c939d;
  width: 96px;
  height: 96px;
  text-align: center;
  border: 1px dashed #d9d9d9;
  border-radius: 8px;
  line-height: 96px;
  cursor: pointer;
}

.image-error {
  width: 96px;
  height: 96px;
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
  line-height: 1.6;
  margin-top: 4px;
}

.save-tip {
  margin-left: 12px;
}
</style>
