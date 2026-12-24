const defaults = {materialSync:true, oneClickTransfer:true, autoTransfer:true};
let cached = {...defaults};
let updatedAt = 0;
let pending = null;
const event = 'FEATURE_ENTRIES_UPDATED';

export async function loadFeatureEntries(vm) {
  if (updatedAt && Date.now()-updatedAt < 15000) return {...cached};
  if (pending) return pending;
  pending = (async () => {
    const r = await vm.$get('/public/feature-entries', {}, {showLoading:false,showError:false});
    if (!r || r.code !== 200 || !r.data || Object.keys(defaults).some(key=>typeof r.data[key] !== 'boolean')) throw new Error('入口配置读取失败');
    cached = Object.keys(defaults).reduce((result,key)=>{result[key]=r.data[key];return result;}, {});
    updatedAt = Date.now();
    if (uni.$emit) uni.$emit(event, {...cached});
    return {...cached};
  })();
  try { return await pending; } finally { pending = null; }
}

export default {
  data() { return {featureEntries:{...cached}}; },
  created() {
    this._featureEntriesListener = values => { this.featureEntries = {...values}; };
    if (uni.$on) uni.$on(event, this._featureEntriesListener);
    this.refreshFeatureEntries();
  },
  onShow() { this.refreshFeatureEntries(); },
  beforeDestroy() {
    this._featureEntriesDisposed = true;
    if (uni.$off) uni.$off(event, this._featureEntriesListener);
  },
  methods: {
    async refreshFeatureEntries() {
      try { const values = await loadFeatureEntries(this); if (!this._featureEntriesDisposed) this.featureEntries = values; }
      catch(e) { /* 保留最后一次状态，真正的执行操作仍由服务端判定。 */ }
    },
    featureEntryEnabled(key) { return this.featureEntries[key] === true; },
    allowFeatureEntry(key) {
      if (this.featureEntryEnabled(key)) return true;
      uni.showToast({title:'该功能暂未开放',icon:'none'});
      return false;
    }
  }
};
