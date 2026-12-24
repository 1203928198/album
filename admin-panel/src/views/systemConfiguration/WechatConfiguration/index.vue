<template>
  <div class="wechat-config-container">
    <el-card class="wechat-config-card" v-loading="loading">
      <template #header>
        <div class="card-header">
          <span>网站应用微信扫码登录配置</span>
          <el-button type="danger" text @click="handleReset">重置默认</el-button>
        </div>
      </template>

      <!-- 只读信息条：配置来源 + 缓存状态 -->
      <div class="info-bar" v-if="source">
        <span class="info-item">
          配置来源：
          <el-tag :type="source === 'redis' ? 'warning' : 'info'" size="small">
            {{ source === 'redis' ? 'Redis' : 'YAML' }}
          </el-tag>
        </span>
        <span class="info-item info-cache">
          缓存剩余 <b>{{ cacheRemainingSeconds }}</b> 秒后刷新
        </span>
      </div>

      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-width="200px"
        class="wechat-config-form"
      >
        <!-- AppID -->
        <el-form-item label="AppID(应用ID)" prop="appId">
          <el-input
            v-model="form.appId"
            placeholder="请输入微信开放平台 AppID"
            style="width: 400px"
          />
        </el-form-item>

        <!-- AppSecret -->
        <el-form-item label="AppSecret(应用密钥)" prop="appSecret">
          <el-input
            v-model="form.appSecret"
            placeholder="请输入微信开放平台 AppSecret"
            style="width: 400px"
            show-password
          />
        </el-form-item>

        <!-- SignKey -->
        <el-form-item label="签名密钥(SignKey)" prop="signKey">
          <el-input
            v-model="form.signKey"
            placeholder="请输入签名密钥"
            style="width: 400px"
            show-password
          />
          <div class="form-tip">前后端签名密钥必须一致，用于接口签名校验</div>
        </el-form-item>

        <!-- CallbackUrl -->
        <el-form-item label="微信回调地址" prop="callbackUrl">
          <el-input
            v-model="form.callbackUrl"
            placeholder="https://你的域名"
            style="width: 500px"
          />
          <div class="form-tip">用于生成web端微信扫码登录的回调地址，https://3.wwyxc.xyz/api/wx/callback</div>
        </el-form-item>

        <!-- AllowedRedirectHosts -->
        <el-form-item label="租户域名白名单" prop="allowedRedirectHosts">
          <div class="host-tags-row">
            <div class="host-tags-container">
              <el-tag
                v-for="(host, index) in form.allowedRedirectHosts.slice(0, 6)"
                :key="index"
                class="host-tag"
              >
                {{ host }}
              </el-tag>
              <span v-if="form.allowedRedirectHosts.length > 6" class="more-hint">
                ... 还有 {{ form.allowedRedirectHosts.length - 6 }} 个域名
              </span>
            </div>
            <el-button type="text" @click="goToDomainList" class="view-domain-btn">
              查看域名
            </el-button>
          </div>
          <div v-if="form.allowedRedirectHosts.length === 0" class="empty-hint">
              暂无域名，请添加租户域名
            </div>
          <div class="add-host-row">
            <el-input
                v-model="newHost"
                placeholder="输入新域名，如 new-tenant.xyz"
                style="width: 300px"
                @keyup.enter="addHost"
            />
            <el-button type="primary" @click="addHost" style="margin-left: 10px;">
                添加域名
              </el-button>
          </div>
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="saving" @click="handleSave">
            确认保存
          </el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted, onUnmounted } from "vue"
import { ElMessage, ElMessageBox } from "element-plus"
import { useRouter } from "vue-router"
import { getWxOpenConfig, updateWxOpenConfig, resetWxOpenConfig } from "@/api/index"

const router = useRouter()
const formRef = ref(null)
const saving = ref(false)
const loading = ref(false)
const source = ref("")
const cacheRemainingSeconds = ref(0)
const newHost = ref("")
let countdownTimer = null

const form = reactive({
  appId: "",
  appSecret: "",
  signKey: "",
  callbackUrl: "",
  allowedRedirectHosts: []
})

// 最后有效值快照 —— 当 Redis 过期回退到 YAML 空数据时，不覆盖表单
let lastGoodSnapshot = null

// 回调地址校验：必须以 https:// 开头
const validateCallbackUrl = (_rule, value, callback) => {
  if (!value) {
    callback(new Error("请输入微信回调地址"))
  } else if (!value.startsWith("https://")) {
    callback(new Error("回调地址必须以 https:// 开头"))
  } else {
    callback()
  }
}

// 从完整 callbackUrl 中提取域名（去掉 /api/wx/callback 后缀）
const extractDomain = (url) => {
  if (!url) return ""
  return url.replace(/\/api\/wx\/callback\/?$/, "")
}

// 根据域名拼接三个完整 URL
const buildUrls = (domain) => {
  const base = domain.replace(/\/+$/, "")
  return {
    callbackUrl: `${base}/api/wx/callback`,
    authEntryUrl: `${base}/api/wx/authorize`,
    authCallbackUrl: `${base}/api/wx/callback`
  }
}

// 域名白名单校验：至少一个
const validateHosts = (_rule, value, callback) => {
  if (!value || value.length === 0) {
    callback(new Error("请至少添加一个租户域名"))
  } else {
    callback()
  }
}

const rules = {
  appId: [{ required: true, message: "请输入 AppID", trigger: "blur" }],
  appSecret: [{ required: true, message: "请输入 AppSecret", trigger: "blur" }],
  signKey: [{ required: true, message: "请输入签名密钥", trigger: "blur" }],
  callbackUrl: [{ required: true, validator: validateCallbackUrl, trigger: "blur" }],
  allowedRedirectHosts: [{ required: true, validator: validateHosts, trigger: "change" }]
}

// 加载配置
const loadConfig = async () => {
  loading.value = true
  try {
    const res = await getWxOpenConfig()
    const body = res.data
    if (body && body.data) {
      const cfg = body.data.config || {}
      const hasData = cfg.appId || cfg.appSecret || cfg.signKey || cfg.callbackUrl || (cfg.allowedRedirectHosts && cfg.allowedRedirectHosts.length > 0)

      if (hasData) {
        // ✅ 后端有真实数据 → 更新表单 + 保存快照
        form.appId = cfg.appId || ""
        form.appSecret = cfg.appSecret || ""
        form.signKey = cfg.signKey || ""
        form.callbackUrl = extractDomain(cfg.callbackUrl || "")
        form.allowedRedirectHosts = cfg.allowedRedirectHosts || []
        lastGoodSnapshot = {
          appId: form.appId,
          appSecret: form.appSecret,
          signKey: form.signKey,
          callbackUrl: form.callbackUrl,
          allowedRedirectHosts: [...form.allowedRedirectHosts]
        }
      } else if (lastGoodSnapshot) {
        // ❌ 后端返回空数据（Redis 过期回退到 YAML），但有之前快照 → 保留上次有效值
        form.appId = lastGoodSnapshot.appId
        form.appSecret = lastGoodSnapshot.appSecret
        form.signKey = lastGoodSnapshot.signKey
        form.callbackUrl = lastGoodSnapshot.callbackUrl
        form.allowedRedirectHosts = [...lastGoodSnapshot.allowedRedirectHosts]
      }
      // ⚠️ else: 既无数据又无快照 → 保持初始空表单（首次加载，确实没配过）

      source.value = body.data.source || ""
      const remaining = Number(body.data.cacheRemainingSeconds)
      cacheRemainingSeconds.value = remaining > 0 ? remaining : (Number(body.data.cacheTtlSeconds) || 60)
      startCountdown()
    }
  } catch (e) {
    console.error("加载微信配置失败:", e)
    ElMessage.error("加载配置失败")
  } finally {
    loading.value = false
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
    const urls = buildUrls(form.callbackUrl)
    await updateWxOpenConfig({
      appId: form.appId,
      appSecret: form.appSecret,
      signKey: form.signKey,
      callbackUrl: urls.callbackUrl,
      authEntryUrl: urls.authEntryUrl,
      authCallbackUrl: urls.authCallbackUrl,
      allowedRedirectHosts: form.allowedRedirectHosts
    })
    ElMessage.success("配置已更新，最多60秒后生效")
    await loadConfig()
  } catch (e) {
    console.error("保存微信配置失败:", e)
    ElMessage.error(e.message || "保存失败")
  } finally {
    saving.value = false
  }
}

// 重置为默认
const handleReset = async () => {
  try {
    await ElMessageBox.confirm(
      "确认重置为 YAML 默认配置？重置后 Redis 中的配置将被清除，系统回退到 application.yml 中的默认值。",
      "确认重置",
      { confirmButtonText: "确认重置", cancelButtonText: "取消", type: "warning" }
    )
    await resetWxOpenConfig()
    ElMessage.success("已重置为YAML默认配置")
    await loadConfig()
  } catch (e) {
    if (e === "cancel" || e === "close") return
    console.error("重置微信配置失败:", e)
    ElMessage.error(e.message || "重置失败")
  }
}

// 添加域名
const addHost = () => {
  const host = newHost.value.trim()
  if (!host) return
  if (form.allowedRedirectHosts.includes(host)) {
    ElMessage.warning("该域名已存在")
    return
  }
  form.allowedRedirectHosts.push(host)
  newHost.value = ""
}

// 删除域名
const removeHost = (index) => {
  form.allowedRedirectHosts.splice(index, 1)
}

// 跳转到域名列表页面
const goToDomainList = () => {
  router.push({ name: 'DomainList' })
}

// 启动倒计时：每秒减 1，到 0 自动刷新
const startCountdown = () => {
  clearInterval(countdownTimer)
  countdownTimer = setInterval(() => {
    if (cacheRemainingSeconds.value > 0) {
      cacheRemainingSeconds.value--
    }
    if (cacheRemainingSeconds.value <= 0) {
      clearInterval(countdownTimer)
      loadConfig()
    }
  }, 1000)
}

onMounted(() => {
  loadConfig()
})

onUnmounted(() => {
  clearInterval(countdownTimer)
})
</script>

<style lang="scss" scoped>
.wechat-config-container {
  padding: 20px;

  .wechat-config-card {
    max-width: 900px;

    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }

    .info-bar {
      display: flex;
      align-items: center;
      padding: 10px 16px;
      margin-bottom: 20px;
      background-color: #f0f9eb;
      border-radius: 4px;
      font-size: 14px;
      color: #606266;

      .info-item {
        display: inline-flex;
        align-items: center;
        gap: 6px;
      }

      .info-cache {
        margin-left: 28px;
        color: #909399;
      }
    }

    .wechat-config-form {
      .form-tip {
        font-size: 12px;
        color: #909399;
        margin-top: 4px;
      }

      .host-tags-row {
        display: flex;
        justify-content: space-between;
        align-items: flex-start;
      }

      .host-tags-container {
        padding: 8px;
        min-width: 600px;
        background: #ffffff;
        border-radius: 4px;

        .host-tag {
          margin-right: 8px;
          margin-bottom: 8px;
        }

        .more-hint {
          color: #909399;
          font-size: 13px;
        }
      }

      .view-domain-btn {
        color: #409eff;
        padding: 0;
        margin-left: 10px;
      }

      .empty-hint {
        color: #c0c4cc;
        font-size: 13px;
        margin-bottom: 8px;
      }

      .add-host-row {
        display: flex;
        align-items: center;
        margin-top: 4px;
      }
    }
  }
}
</style>
