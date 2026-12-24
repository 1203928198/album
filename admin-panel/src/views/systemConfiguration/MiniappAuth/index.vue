<template>
  <div class="miniapp-auth-container">
    <el-card class="miniapp-auth-card" v-loading="loading">
      <template #header>
        <div class="card-header">
          <span>URL Scheme 环境版本</span>
          <el-button type="danger" text @click="handleReset">重置为默认 → develop</el-button>
        </div>
      </template>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="120px"
        class="miniapp-auth-form"
      >
        <!-- 小程序 AppId（可读写） -->
        <el-form-item label="小程序" prop="appId">
          <el-input
            v-model="form.appId"
            placeholder="请输入小程序 AppId"
            style="width: 360px"
          />
        </el-form-item>

        <!-- 小程序密钥（可读写，脱敏展示） -->
        <el-form-item label="密钥" prop="appSecret">
          <el-input
            v-model="form.appSecret"
            placeholder="请输入小程序密钥"
            style="width: 360px"
            show-password
          />
          <div class="form-tip">
            加载时脱敏展示（前4+后4）。不修改请保留 <code>****</code>，修改请粘贴完整密钥
          </div>
        </el-form-item>

        <!-- 环境版本 -->
        <el-form-item label="环境版本" prop="envVersion">
          <el-select
            v-model="form.envVersion"
            placeholder="请选择环境版本"
            style="width: 200px"
          >
            <el-option label="develop（开发版）" value="develop" />
            <el-option label="trial（体验版）" value="trial" />
            <el-option label="release（正式版）" value="release" />
          </el-select>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="saving" @click="handleSave">
            保存
          </el-button>
        </el-form-item>
      </el-form>

      <!-- 警告提示 -->
      <div class="warning-bar">
        <el-alert
          title="仅影响 H5 跳转小程序链接"
          type="warning"
          :closable="false"
          show-icon
        >
          <template #default>
            <p style="margin: 0; line-height: 1.8;">
              此配置仅控制 H5 页面通过 URL Scheme 跳转小程序时的目标环境版本。<br />
              <strong>不影响登录 / 支付 / 小程序码等其他功能。</strong>
            </p>
          </template>
        </el-alert>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from "vue"
import { ElMessage, ElMessageBox } from "element-plus"
import { getUrlSchemeConfig, updateUrlSchemeConfig } from "@/api/index"

const formRef = ref(null)
const loading = ref(false)
const saving = ref(false)

const form = reactive({
  appId: "",
  appSecret: "",
  envVersion: "develop"
})

// 原始脱敏密钥，用于判断用户是否修改了密钥
let originalMaskedSecret = ""

// 表单校验规则
const rules = {
  appId: [{ required: true, message: "请输入小程序 AppId", trigger: "blur" }],
  appSecret: [
    { required: true, message: "请输入小程序密钥", trigger: "blur" },
    {
      validator: (_rule, value, callback) => {
        // 允许保留 **** 占位（表示不修改密钥）
        if (value === "****" || value === originalMaskedSecret) {
          callback()
          return
        }
        // 如果修改了，则必须是完整的 hex 密钥（通常 32 位）
        if (value.includes("*")) {
          callback(new Error("密钥不完整，请粘贴完整密钥或保留 **** 不修改"))
          return
        }
        if (value.length < 16) {
          callback(new Error("密钥长度不足，请检查"))
          return
        }
        callback()
      },
      trigger: "blur"
    }
  ],
  envVersion: [{ required: true, message: "请选择环境版本", trigger: "change" }]
}

// 加载配置
const loadConfig = async () => {
  loading.value = true
  try {
    const res = await getUrlSchemeConfig()
    const body = res.data
    if (body && body.data) {
      form.appId = body.data.appId || ""
      form.appSecret = body.data.appSecret || ""
      form.envVersion = body.data.envVersion || "develop"
      // 记录原始脱敏值，用于后续判断
      originalMaskedSecret = body.data.appSecret || ""
    }
  } catch (e) {
    console.error("加载 URL Scheme 配置失败:", e)
    ElMessage.error("加载配置失败")
  } finally {
    loading.value = false
  }
}

// 构建请求体：密钥未修改则传 **** 占位
const buildPayload = () => {
  const secret = form.appSecret
  // 如果密钥与加载时的脱敏值相同，或就是 "****"，则传占位符
  const isUnchanged = secret === originalMaskedSecret || secret === "****" || secret.includes("****")
  return {
    appId: form.appId,
    appSecret: isUnchanged ? "****" : secret,
    envVersion: form.envVersion
  }
}

// 保存
const handleSave = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch {
    return
  }

  saving.value = true
  try {
    await updateUrlSchemeConfig(buildPayload())
    ElMessage.success("配置已更新")
    await loadConfig()
  } catch (e) {
    console.error("保存 URL Scheme 配置失败:", e)
    ElMessage.error(e.message || "保存失败")
  } finally {
    saving.value = false
  }
}

// 重置为默认（仅重置环境版本）
const handleReset = async () => {
  try {
    await ElMessageBox.confirm(
      "确认将环境版本重置为 develop（开发版）？",
      "确认重置",
      { confirmButtonText: "确认重置", cancelButtonText: "取消", type: "warning" }
    )
    await updateUrlSchemeConfig({
      appId: form.appId,
      appSecret: "****",
      envVersion: "develop"
    })
    form.envVersion = "develop"
    ElMessage.success("已重置为 develop（开发版）")
  } catch (e) {
    if (e === "cancel" || e === "close") return
    console.error("重置 URL Scheme 配置失败:", e)
    ElMessage.error(e.message || "重置失败")
  }
}

onMounted(() => {
  loadConfig()
})
</script>

<style lang="scss" scoped>
.miniapp-auth-container {
  padding: 20px;

  .miniapp-auth-card {
    max-width: 700px;

    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }

    .miniapp-auth-form {
      .form-tip {
        font-size: 12px;
        color: #909399;
        margin-top: 4px;

        code {
          background: #f0f2f5;
          padding: 1px 5px;
          border-radius: 3px;
          font-size: 12px;
        }
      }
    }

    .warning-bar {
      margin-top: 16px;
    }
  }
}
</style>
