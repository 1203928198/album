<template>
  <div>
    <div class="toolbar">
      <el-select v-model="type" clearable placeholder="全部任务类型" @change="search">
        <el-option v-for="item in types" :key="item.key" :label="item.name" :value="item.key" />
      </el-select>
      <el-button @click="load">刷新</el-button>
    </div>
    <el-alert v-if="error" :title="error" type="error" :closable="false" />
    <el-table :data="rows" border v-loading="loading">
      <el-table-column prop="id" label="任务ID" min-width="120" />
      <el-table-column prop="product_id" label="商品ID" min-width="120" />
      <el-table-column label="任务类型" min-width="140"><template #default="{row}">{{ names[row.product_type] || row.product_type }}</template></el-table-column>
      <el-table-column prop="syncStatus" label="同步状态" min-width="120" />
      <el-table-column prop="update_time" label="更新时间" min-width="180" />
    </el-table>
    <el-pagination v-model:current-page="page" :page-size="20" :total="total" layout="total, prev, pager, next" @current-change="load" />
  </div>
</template>
<script setup>
import { ref, onMounted } from 'vue'
import request from '@/utils/request'
const names={single_move:'单次搬家',one_click_move:'一键搬家',auto_move:'自动转图搬家',batch_transfer:'批量转存',auto_transfer:'自动转存'}
const types=ref(Object.entries(names).map(([key,name])=>({key,name}))), rows=ref([]), loading=ref(false), error=ref(''), type=ref(''), page=ref(1), total=ref(0)
async function load(){
  loading.value=true
  error.value=''
  try {
    const res=await request({url:'/admin/es-sync-stats/ocr/tasks',method:'get',params:{type:type.value || undefined,page:page.value,size:20}})
    rows.value=res.data.data.records
    total.value=Number(res.data.data.total)
  } catch(e){error.value=e.message || 'OCR 同步列表加载失败'}
  finally{loading.value=false}
}
function search(){page.value=1;load()}
onMounted(load)
defineExpose({load})
</script>
<style scoped>
.toolbar{display:flex;gap:12px;margin-bottom:12px}.el-pagination{margin-top:16px}
</style>
