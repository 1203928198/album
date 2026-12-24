<template>
  <div v-loading="loading" class="entry-settings">
    <el-alert v-if="error" :title="error" type="error" :closable="false" />
    <el-alert title="关闭后隐藏对应入口，并禁止对应的新建操作；已有任务继续执行，停止和删除操作保留。配置最多30秒同步到其他服务，客户端返回页面时刷新。" type="info" :closable="false" />
    <el-form label-width="150px">
      <el-form-item v-for="item in entries" :key="item.key" :label="item.name">
        <el-switch v-model="form[item.key]" :disabled="!ready || saving" />
        <span class="entry-state">{{ form[item.key] ? '开放' : '关闭' }}</span>
      </el-form-item>
      <el-form-item>
        <el-button type="primary" :loading="saving" :disabled="!ready || loading" @click="save">保存设置</el-button>
        <el-button :disabled="loading || saving" @click="load">重新加载</el-button>
      </el-form-item>
    </el-form>
  </div>
</template>
<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { getFeatureEntries, saveFeatureEntries, controlResult } from '@/api/feedbackControls'
const entries = [{key:'materialSync',name:'素材同步'}, {key:'oneClickTransfer',name:'一键转存'}, {key:'autoTransfer',name:'自动转存'}]
const form = reactive({materialSync:true,oneClickTransfer:true,autoTransfer:true})
const loading=ref(false), saving=ref(false), ready=ref(false), error=ref('')
function apply(data) {
  if (!data || entries.some(item=>typeof data[item.key] !== 'boolean')) throw new Error('入口配置格式错误')
  Object.assign(form, data)
}
async function load() {
  if (loading.value || saving.value) return
  loading.value=true; ready.value=false; error.value=''
  try { apply(controlResult(await getFeatureEntries())); ready.value=true }
  catch(e) { error.value=e.message || '加载失败，请重试' }
  finally { loading.value=false }
}
async function save() {
  if (!ready.value || saving.value || loading.value) return
  saving.value=true; error.value=''
  try { apply(controlResult(await saveFeatureEntries({...form}))); ElMessage.success('入口设置已保存') }
  catch(e) { error.value=e.message || '保存失败，请重试' }
  finally { saving.value=false }
}
onMounted(load)
</script>
<style scoped>
.entry-settings { max-width:900px; min-height:200px; }
.el-alert { margin-bottom:20px; }
.entry-state { margin-left:14px; color:#606266; }
</style>
