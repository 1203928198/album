<template>
  <section class="ocr-sync" v-loading="loading && !items.length">
    <div class="section-head"><span class="badge">OCR 任务同步</span><el-button size="small" :loading="refreshing || computing" @click="refresh">刷新</el-button><span>{{ snapshotAt }}</span><span v-if="computing">{{ items.length ? '更新中' : '统计生成中' }}</span></div>
    <el-alert v-if="error" :title="error" type="error" :closable="false" />
    <div class="cards"><div v-for="item in items" :key="item.key" class="box"><div>{{ item.name }}</div><strong>{{ number(item.total) }}</strong><div class="counts"><span class="ok">已同步 {{ number(item.synced) }}</span><span class="warn">未同步 {{ number(item.pending) }}</span><span class="danger">失败 {{ item.failedTruncated ? '≥' : '' }}{{ number(item.failed) }}</span></div></div></div>
  </section>
</template>
<script setup>
import { ref, onMounted, onActivated, onDeactivated, onUnmounted } from 'vue'
import request from '@/utils/request'
const items=ref([]), loading=ref(false), error=ref(''), snapshotAt=ref(''), computing=ref(false), refreshing=ref(false)
const number=value=>Number(value || 0).toLocaleString()
let pollTimer=null, autoTimer=null, requestId=0, targetSeq=0, active=true, activatedOnce=false
const hidden=()=>typeof document!=='undefined' && document.hidden
function stopPolling(){if(pollTimer!==null)clearTimeout(pollTimer);pollTimer=null}
function schedulePoll(){stopPolling();pollTimer=setTimeout(()=>active&&!hidden()?load():undefined,1500)}
async function load(){
  if(!active)return
  const current=++requestId
  stopPolling()
  loading.value=true
  error.value=''
  try {
    const res=await request({url:'/admin/es-sync-stats/ocr/overview',method:'get'})
    if(current!==requestId || !active)return
    const data=res.data.data
    if(data.snapshotAt){items.value=data.items;snapshotAt.value=data.snapshotAt}
    computing.value=Boolean(data.computing)
    error.value=data.refreshError || ''
    if(targetSeq && Number(data.snapshotSeq || 0)>=targetSeq)targetSeq=0
    if(computing.value && !error.value)schedulePoll()
  } catch(e) {
    if(current!==requestId || !active)return
    error.value=e.message || 'OCR 同步统计加载失败'
    computing.value=false
  } finally {
    if(current===requestId)loading.value=false
  }
}
async function refresh(){
  if(!active)return
  ++requestId
  loading.value=false
  stopPolling()
  refreshing.value=true
  error.value=''
  try{
    const res=await request({url:'/admin/es-sync-stats/ocr/snapshot/refresh',method:'post'})
    if(!active)return
    targetSeq=Number(res.data.data.pendingTargetSeq || 0)
    await load()
  }catch(e){error.value=e.message || 'OCR 同步统计刷新失败';computing.value=false}
  finally{refreshing.value=false}
}
function startAutoRefresh(){if(autoTimer===null)autoTimer=setInterval(()=>{if(active&&!hidden()&&!loading.value&&!refreshing.value)load()},60000)}
function pause(){active=false;++requestId;stopPolling();if(autoTimer!==null)clearInterval(autoTimer);autoTimer=null;loading.value=false}
onMounted(()=>{load();startAutoRefresh()})
onActivated(()=>{active=true;startAutoRefresh();if(activatedOnce)load();activatedOnce=true})
onDeactivated(pause)
onUnmounted(pause)
defineExpose({load,refresh})
</script>
<style scoped>
.ocr-sync{margin-top:24px}.section-head{display:flex;align-items:center;gap:12px;flex-wrap:wrap;color:#909399;font-size:14px;margin-bottom:14px}.badge{background:#ecf5ff;color:#409eff;border:1px solid #d9ecff;border-radius:16px;padding:4px 14px;font-weight:600}.cards{display:flex;flex-wrap:wrap;gap:16px;margin-bottom:20px}.box{flex:1 1 240px;max-width:340px;padding:22px;background:#fafafa;border:1px solid #ebeef5;border-radius:4px;color:#606266}.box strong{display:block;font-size:28px;color:#303133;margin:14px 0}.counts{display:flex;gap:12px;flex-wrap:wrap;font-size:14px}.ok{color:#67c23a}.warn{color:#e6a23c}.danger{color:#f56c6c}.toolbar{display:flex;gap:12px;margin-bottom:12px}.el-pagination{margin-top:16px}
</style>
