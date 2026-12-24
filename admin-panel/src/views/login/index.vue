<template>
  <div class="login-container">
    <div class="login-background">
      <div class="login-decoration-left"></div>
      <div class="login-decoration-right"></div>
    </div>
    <div class="login-content">
      <div class="login-form-container">
        <div class="logo-container">
          <div class="logo">
            <el-icon class="logo-icon"><Setting /></el-icon>
          </div>
          <h2 class="system-name">管理系统</h2>
        </div>

        <h3 class="welcome-text">欢迎登录</h3>

        <el-form
          ref="loginFormRef"
          :model="loginForm"
          :rules="loginRules"
          class="login-form"
          @keyup.enter="handleLogin"
        >
          <el-form-item prop="username">
            <el-input
              v-model="loginForm.username"
              placeholder="请输入用户名"
              type="text"
              tabindex="1"
              :prefix-icon="User"
              size="large"
            />
          </el-form-item>

          <el-form-item prop="password">
            <el-input
              v-model="loginForm.password"
              placeholder="请输入密码"
              :type="passwordVisible ? 'text' : 'password'"
              tabindex="2"
              :prefix-icon="Lock"
              size="large"
            >
              <template #suffix>
                <el-icon
                  class="password-icon"
                  @click="passwordVisible = !passwordVisible"
                >
                  <component :is="passwordVisible ? 'View' : 'Hide'" />
                </el-icon>
              </template>
            </el-input>
          </el-form-item>
          <el-form-item prop="code">
            <el-input
              style="width: 300px"
              v-model="loginForm.code"
              placeholder="请输入验证码"
            >
            </el-input>
            <p class="auth-code" @click="changeCode">
              <img :src="authcode" alt="" />
            </p>
          </el-form-item>

<!--          <div class="login-options">
            <el-checkbox v-model="rememberMe">记住我</el-checkbox>
            <a href="javascript:void(0)" class="forgot-password">忘记密码？</a>
          </div>-->

          <!-- 注意：本页**不提供**任何"开发登录 / 快速登录 / 免密登录"按钮。
               历史版本这里有过一个走 /auth/devLogin 的调试按钮（见 git 提交 000372b），
               已按要求注释移除；后端 DevAuthController 也带 @Profile("local")
               + auth.dev.enabled 双开关，dev/proud 环境不会注册该接口。 -->
          <el-form-item class="login-btn">
            <el-button
              type="primary"
              :loading="loading"
              @click="handleLogin"
              size="large"
              class="submit-btn"
            >
              登录
            </el-button>
          </el-form-item>
        </el-form>
      </div>

      <div class="login-footer">
        <p>© 2023 管理系统 版权所有</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from "vue";
import { useRouter, useRoute } from "vue-router";
import { useStore } from "vuex";
import { ElMessage } from "element-plus";
import { User, Lock, View, Hide, Setting } from "@element-plus/icons-vue";
import { login, authCode } from "@/api";
// 换账号登录时必须作废上一个账号的菜单权限缓存，否则新账号会先看到旧账号的菜单
import { clearAdminPermissionCache } from "@/permission/menuPermissions";

const router = useRouter();
const route = useRoute();
const store = useStore();

// 登录表单
const loginForm = ref({
  // username: "admin",
  // password: "123456",
  username: "",
  password: "",
  code: "",
  uuid: "",
});
const authcode = ref("");
// 表单验证规则
const loginRules = {
  username: [{ required: true, message: "请输入用户名", trigger: "blur" }],
  password: [{ required: true, message: "请输入密码", trigger: "blur" }],
  code: [{ required: true, message: "请输入验证码", trigger: "blur" }],
};

const loading = ref(false);
const passwordVisible = ref(false);
const loginFormRef = ref(null);
const rememberMe = ref(false);
/*
// 模拟登陆
const simulateLogin = (data) => {
  let res = {
    user: {
      authorities: [
        {
          authority: "admin",
        },
      ],
      dataScopes: [],
      nickName: "管理员",
      roles: ["admin"],
      user: {
        avatarName: "avatar-202505050833523.png",
        avatarPath: "C:\\eladmin\\avatar\\avatar-202505050833523.png",
        createTime: "2018-08-23 09:11:56",
        dept: {
          hasChildren: false,
          id: 2,
          label: "研发部",
          leaf: true,
          name: "研发部",
          subCount: 0,
        },
        deptId: 2,
        email: "201507802@qq.com",
        enabled: true,
        gender: "男",
        id: 1,
        isAdmin: true,
        jobs: [],
        nickName: "管理员",
        password:
          "$2a$10$Egp1/gvFlt7zhlXVfEFw4OfWQCGPw0ClmMcc6FjTnvXNRVf9zdMRa",
        phone: "18888888888",
        pwdResetTime: "2020-05-03 16:38:31",
        roles: [],
        updateBy: "admin",
        updateTime: "2020-09-05 10:43:31",
        username: "admin",
        token: "",
      },
      userType: 1,
    },
    token:
      "Bearer eyJhbGciOiJIUzUxMiJ9.eyJ1aWQiOiI1OTY5MTA4ZDBhNzM0NzhlYTYxMDU1NWI1NGU3ODA2ZiIsInR5cGUiOjEsInVzZXJJZCI6IjEiLCJzdWIiOiJhZG1pbiJ9.E_fjhlQs-GvMGs9gp5stUGDBye216pWNQQmT73Q1mR0ys0A5WqoYbNZXG-kBBactuCMdwA07MJjFlzwW3-PkGw",
  };
  if (res) {
    // 存储登录信息
    let token = res.token;
    let userInfo = res.user;
    store.commit("SET_TOKEN", token);
    store.commit("SET_USER_INFO", userInfo);

    // 记住我功能
    if (rememberMe.value) {
      localStorage.setItem("remember_username", loginForm.value.username);
    } else {
      localStorage.removeItem("remember_username");
    }

    ElMessage.success("登录成功");

    // 获取重定向地址
    const redirect = route.query.redirect;
    router.replace(redirect ? decodeURIComponent(redirect) : "/dashboard");
  } else {
    ElMessage.error(res.message || "登录失败");
  }
};*/
// 登录方法
const handleLogin = () => {
  loginFormRef.value.validate((valid) => {
    if (valid) {
      loading.value = true;
      login({
        username: loginForm.value.username,
        // password: encrypt(loginForm.value.password),
        password: loginForm.value.password,
        code: loginForm.value.code,
        uuid: loginForm.value.uuid,
      })
        .then((res) => {
          // 后端所有失败（密码错误、验证码错误、IP/地区不在白名单、账号被禁用…）
          // 都是 HTTP 200 + success=false + message，具体原因只在这个 message 里。
          const payload = res && res.data ? res.data : null
          const token = payload && payload.data ? payload.data.token : null
          if (!payload || payload.success === false || !token) {
            // 不再用兜底文案覆盖后端原因；只有真的没拿到 message 时才退化成通用提示
            ElMessage.error((payload && payload.message) || "登录失败：未获取到登录凭证");
            return;
          }
          // 存储登录信息
          let userInfo = payload.data;
          store.commit("SET_TOKEN", token);
          store.commit("SET_USER_INFO", userInfo);
          localStorage.setItem("token", token);
          localStorage.setItem("userInfo", JSON.stringify(userInfo));
          clearAdminPermissionCache();
          console.log("登录--", JSON.parse(localStorage.getItem("userInfo")))

          // 记住我功能
          if (rememberMe.value) {
            localStorage.setItem(
              "remember_username",
              loginForm.value.username
            );
          } else {
            localStorage.removeItem("remember_username");
          }

          ElMessage.success("登录成功");

          // 获取重定向地址
          const redirect = route.query.redirect;
          router.replace(
            redirect ? decodeURIComponent(redirect) : "/dashboard"
          );
        })
        .catch((error) => {
          console.error("登录失败", error);
          // 响应拦截器对"业务失败"是 Promise.reject(new Error(后端message))，
          // 对"HTTP 非 2xx"则是原始 axios error。两处都优先取后端文案。
          const backendMessage =
            (error && error.response && error.response.data && error.response.data.message) ||
            (error && error.message);
          const isNetworkError = error && (error.code === 'ECONNABORTED' || /Network Error|Failed to fetch/i.test(error.message || ''));
          ElMessage.error(
            backendMessage && !/Network Error|Failed to fetch/i.test(backendMessage)
              ? backendMessage
              : (isNetworkError ? "网络异常，请检查网络后重试" : "登录失败，请稍后再试")
          );
        })
        .finally(() => {
          loading.value = false;
        });
    }
  });
};

//切换验证码
const changeCode = () => {
  authCode().then((res) => {
    loginForm.value.uuid = res.data.data.uuid;
    authcode.value = res.data.data.img;
  });
};
const AuthCode = () => {
  authCode().then((res) => {
    loginForm.value.uuid = res.data.data.uuid;
    authcode.value = res.data.data.img;
  });
};

AuthCode();

// 初始化记住的用户名
onMounted(() => {
  const savedUsername = localStorage.getItem("remember_username");
  if (savedUsername) {
    loginForm.value.username = savedUsername;
    rememberMe.value = true;
  }
});
</script>

<style lang="scss" scoped>
.login-container {
  position: relative;
  display: flex;
  justify-content: center;
  align-items: center;
  height: 100vh;
  width: 100%;
  background: linear-gradient(135deg, #f5f7fa 0%, #eef2f6 100%);
  overflow: hidden;
}

.login-background {
  position: absolute;
  top: 0;
  left: 0;
  width: 100%;
  height: 100%;
  z-index: 0;

  .login-decoration-left {
    position: absolute;
    top: -100px;
    left: -100px;
    width: 500px;
    height: 500px;
    border-radius: 50%;
    background: linear-gradient(
      135deg,
      rgba(64, 158, 255, 0.1) 0%,
      rgba(100, 181, 246, 0.2) 100%
    );
    opacity: 0.7;
    z-index: -1;
  }

  .login-decoration-right {
    position: absolute;
    bottom: -150px;
    right: -150px;
    width: 600px;
    height: 600px;
    border-radius: 50%;
    background: linear-gradient(
      135deg,
      rgba(100, 181, 246, 0.2) 0%,
      rgba(64, 158, 255, 0.1) 100%
    );
    opacity: 0.7;
    z-index: -1;
  }
}

.login-content {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 100%;
  max-width: 500px;
  z-index: 1;
}

.login-form-container {
  width: 100%;
  padding: 40px;
  background: #fff;
  border-radius: 12px;
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.05);

  .logo-container {
    display: flex;
    align-items: center;
    justify-content: center;
    margin-bottom: 20px;

    .logo {
      display: flex;
      align-items: center;
      justify-content: center;
      width: 50px;
      height: 50px;
      background: linear-gradient(135deg, #409eff 0%, #64b5f6 100%);
      border-radius: 12px;
      margin-right: 12px;

      .logo-icon {
        font-size: 28px;
        color: #fff;
      }
    }

    .system-name {
      font-size: 24px;
      color: #303133;
      font-weight: 600;
      margin: 0;
    }
  }

  .welcome-text {
    text-align: center;
    font-size: 20px;
    color: #606266;
    margin: 0 0 30px;
    font-weight: 500;
  }

  .login-form {
    .login-options {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 20px;
      font-size: 14px;

      .forgot-password {
        color: #909399;
        text-decoration: none;
        transition: color 0.3s;

        &:hover {
          color: #409eff;
        }
      }
    }

    .login-btn {
      margin-bottom: 0;

      .submit-btn {
        width: 100%;
        height: 44px;
        font-size: 16px;
        border-radius: 4px;
        transition: all 0.3s;
        background: linear-gradient(135deg, #409eff 0%, #64b5f6 100%);
        border: none;

        &:hover {
          transform: translateY(-2px);
          box-shadow: 0 6px 16px rgba(64, 158, 255, 0.3);
        }
      }
    }
    .auth-code {
      width: 114px;
      height: 40px;
      img {
        width: 100%;
        height: 100%;
      }
    }
  }
}

.login-footer {
  margin-top: 24px;
  text-align: center;

  p {
    font-size: 14px;
    color: #909399;
  }
}

.el-input {
  margin-bottom: 5px;

  :deep(.el-input__wrapper) {
    box-shadow: 0 0 0 1px #dcdfe6 inset;
    border-radius: 6px;
    padding: 0 15px;
    transition: all 0.3s;

    &:hover {
      box-shadow: 0 0 0 1px #c0c4cc inset;
    }

    &.is-focus {
      box-shadow: 0 0 0 1px #409eff inset;
    }
  }

  :deep(.el-input__inner) {
    height: 44px;
  }
}

.password-icon {
  cursor: pointer;
  font-size: 16px;
  color: #909399;

  &:hover {
    color: #409eff;
  }
}

/* 响应式调整 */
@media (max-width: 576px) {
  .login-content {
    max-width: 90%;
  }

  .login-form-container {
    padding: 25px;
  }
}
</style>
