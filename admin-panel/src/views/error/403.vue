<template>
  <div class="error-page">
    <div class="error-content">
      <div class="error-code">403</div>
      <div class="error-desc">当前账号未被分配该菜单权限，请联系超级管理员</div>
      <el-button type="primary" @click="goBack">返回可访问页面</el-button>
    </div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'
import { loadAdminPermissions, firstAllowedPath } from '@/permission/menuPermissions'

const router = useRouter()

/**
 * 返回"当前账号真正有权限的第一个页面"。
 * 不能直接 push('/')：'/' 会重定向到 /ocr-stats，子管理员没这个权限时会被守卫再弹回来，形成死循环。
 */
const goBack = async () => {
  try {
    const state = await loadAdminPermissions()
    const target = firstAllowedPath(state.codes || [])
    router.push(target || '/login')
  } catch (e) {
    router.push('/login')
  }
}
</script>

<style lang="scss" scoped>
.error-page {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 100%;
  min-height: 600px;

  .error-content {
    text-align: center;

    .error-code {
      font-size: 200px;
      font-weight: bold;
      color: #e6a23c;
      line-height: 1;
      margin-bottom: 20px;
    }

    .error-desc {
      font-size: 22px;
      color: #606266;
      margin-bottom: 30px;
    }
  }
}
</style>
