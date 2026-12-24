// Serialize history mutations per captured account; never import another account's legacy cache.
const queues = new Map();
const identity = () => ({ id:String(uni.getStorageSync('id') || ''), token:String(uni.getStorageSync('token') || '') });
const current = account => { const now=identity(); return now.id===account.id && now.token===account.token; };
export function syncSearchHistory(vm, action='load', keyword='') {
  const account=identity();
  if (!account.id || !account.token) return Promise.resolve([]);
  const key=account.id+':'+account.token;
  const run=(queues.get(key) || Promise.resolve()).catch(()=>{}).then(async()=>{
    const options={authToken:account.token,skipAuthRedirect:true,showLoading:false,showError:false};
    const base='/user/search/history';
    let response;
    if(action==='load') response=await vm.$get(base,{},options);
    else if(action==='save') response=await vm.$post(base,{keyword},options);
    else if(action==='remove') response=await vm.$post(base+'/remove',{keyword},options);
    else if(action==='clear') response=await vm.$post(base+'/clear',{},options);
    else throw new Error('未知历史操作');
    if(!response || response.code!==200 || !Array.isArray(response.data)) throw new Error('搜索历史同步失败，请重试');
    if(!current(account)) return null;
    return response.data.map(String).slice(0,20);
  });
  queues.set(key,run);
  run.finally(()=>{if(queues.get(key)===run)queues.delete(key);}).catch(()=>{});
  return run;
}
