<template>
  <div class="error-page">
    <div class="error-content">
      <div class="error-code">404</div>
      <div class="error-desc">抱歉，您访问的页面不存在</div>
      <el-button type="primary" @click="goHome">返回首页</el-button>
    </div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'

const router = useRouter()

const goHome = () => {
  router.push('/')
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
      color: #409EFF;
      line-height: 1;
      margin-bottom: 20px;
    }
    
    .error-desc {
      font-size: 24px;
      color: #606266;
      margin-bottom: 30px;
    }
  }
}
</style> 