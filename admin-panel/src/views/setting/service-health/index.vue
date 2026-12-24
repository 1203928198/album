<template>
  <div class="service-health">
    <div class="health-toolbar"><el-button :loading="loading" @click="load">刷新状态</el-button><span v-if="checkedAt">检测时间：{{ checkedAt }}</span></div>
    <el-alert v-if="error" :title="error" type="error" :closable="false" />
    <el-table v-loading="loading" :data="services" border>
      <el-table-column prop="name" label="服务" />
      <el-table-column label="状态"><template #default="{row}"><el-tag :type="row.status === 'UP' ? 'success' : ['DOWN','OUT_OF_SERVICE','TIMEOUT'].includes(row.status) ? 'danger' : 'warning'">{{ labels[row.status] || '未知' }}</el-tag></template></el-table-column>
      <el-table-column label="检测耗时"><template #default="{row}">{{row.elapsedMs}} ms</template></el-table-column>
    </el-table>
    <p class="health-note">展示数据库、Redis和RabbitMQ的实时探测结果，结果缓存10秒。未注册检测器显示“未配置”；失败、超时和繁忙均单独显示。</p>
  </div>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import { getServiceHealth, controlResult } from '@/api/feedbackControls'
const services=ref([]), checkedAt=ref(''), error=ref(''), loading=ref(false)
const labels={UP:'正常',DOWN:'异常',OUT_OF_SERVICE:'不可用',UNKNOWN:'未知',TIMEOUT:'检测超时',BUSY:'检测繁忙',NOT_CONFIGURED:'未配置'}
async function load() {
  if (loading.value) return
  loading.value=true; error.value=''
  try {
    const data=controlResult(await getServiceHealth())
    if (!data || !Array.isArray(data.services)) throw new Error('健康状态响应格式错误')
    services.value=data.services
    checkedAt.value=new Date(data.checkedAt).toLocaleString()
  } catch(e) { error.value=e.message || '检测失败，请重试' }
  finally { loading.value=false }
}
onMounted(load)
</script>
<style scoped>
.service-health { max-width:1000px; }
.health-toolbar { display:flex; align-items:center; gap:18px; margin-bottom:20px; }
.el-alert { margin-bottom:16px; }
.health-note { color:#909399; line-height:1.8; }
</style>
