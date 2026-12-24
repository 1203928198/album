<template>
  <div class="setting-container">
    <el-card class="setting-card">
      <template #header>
        <div class="card-header">
          <span>{{ pageTitle }}</span>
        </div>
      </template>
      
      <div class="setting-content">
        <div class="setting-image">
          <el-image src="https://cube.elemecdn.com/3/7c/3ea6beec64369c2642b92c6726f1epng.png" />
        </div>
        <h2>{{ pageTitle }}功能正在建设中</h2>
        <p>该功能正在积极开发中，即将上线。</p>
        <p>请稍后再访问或联系系统管理员了解更多信息。</p>
        <el-button type="primary" @click="goBack">返回</el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const route = useRoute()
const router = useRouter()

// 根据路由获取页面标题
const pageTitle = computed(() => {
  return route.meta.title || '系统设置'
})

// 返回上一页
const goBack = () => {
  router.go(-1)
}
</script>

<style lang="scss" scoped>
.setting-container {
  padding: 20px;
  
  .setting-card {
    max-width: 800px;
    margin: 0 auto;
    
    .card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
    
    .setting-content {
      display: flex;
      flex-direction: column;
      align-items: center;
      padding: 40px 0;
      
      .setting-image {
        margin-bottom: 20px;
        
        .el-image {
          width: 150px;
          height: 150px;
        }
      }
      
      h2 {
        margin-bottom: 20px;
        color: #303133;
      }
      
      p {
        margin: 5px 0;
        color: #606266;
        font-size: 16px;
        text-align: center;
      }
      
      .el-button {
        margin-top: 20px;
      }
    }
  }
}
</style> 