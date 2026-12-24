<template>
  <u-popup v-model="show" mode="bottom" border-radius="24" closeable @close="cancel">
    <view class="viewer-users">
      <text class="title">选择可查看商品的用户</text>
      <view class="search"><input v-model="keyword" placeholder="搜索关注用户的昵称或备注" @confirm="search" /><button size="mini" @click="search">搜索</button></view>
      <text class="summary">已选{{ selectedIds.length }}人，最多500人</text>
      <scroll-view scroll-y class="users" @scrolltolower="loadMore">
        <checkbox-group @change="changeSelection">
          <label v-for="person in candidates" :key="String(person.id || person.userId)" class="person">
            <checkbox :value="String(person.id || person.userId)" :checked="selectedIds.includes(String(person.id || person.userId))" color="#3576f5" />
            <text>{{ person.remark || person.nickname || person.username || '未命名用户' }}</text>
          </label>
        </checkbox-group>
        <text v-if="loading" class="hint">加载中…</text>
        <text v-else-if="error" class="hint error" @click="loadMore">{{ error }}，点击重试</text>
        <text v-else-if="!candidates.length" class="hint">暂无匹配用户，可先在好友页关注对方。</text>
        <text v-else-if="!finished" class="hint" @click="loadMore">加载更多</text>
      </scroll-view>
      <button class="confirm" @click="confirm">确定</button>
    </view>
  </u-popup>
</template>
<script>
export default {
  data() { return { show:false, resolve:null, selectedIds:[], selectedUsers:[], candidates:[], keyword:'', page:1, finished:false, loading:false, error:'', requestId:0 }; },
  methods: {
    open(ids = [], users = []) {
      if (this.resolve) this.resolve(null);
      this.requestId++; this.selectedIds = ids.map(String); this.selectedUsers = users.slice(); this.keyword = ''; this.page = 1; this.finished = false; this.loading = false; this.error = '';
      this.candidates = users.slice(); this.show = true;
      const result = new Promise(resolve => { this.resolve = resolve; }); this.loadMore(); return result;
    },
    async loadMore() {
      if (!this.show || this.loading || this.finished) return;
      const requestId = ++this.requestId; this.loading = true; this.error = '';
      try {
        const result = await this.$get('/user/follow/following', { page:this.page, size:50, searchWords:this.keyword }, { showLoading:false, showError:false });
        if (requestId !== this.requestId || !this.show) return;
        if (!result || result.code !== 200) throw new Error(result && result.message || '用户加载失败');
        const rows = result.data && Array.isArray(result.data.list) ? result.data.list : [];
        const users = new Map(this.candidates.map(user => [String(user.id || user.userId), user]));
        rows.forEach(user => users.set(String(user.id || user.userId), user)); this.candidates = Array.from(users.values());
        this.finished = rows.length < 50; this.page++;
      } catch (error) { if (requestId === this.requestId) this.error = error.message || '用户加载失败'; }
      finally { if (requestId === this.requestId) this.loading = false; }
    },
    search() { this.requestId++; this.loading = false; this.candidates = []; this.page = 1; this.finished = false; this.loadMore(); },
    changeSelection(event) {
      const visibleIds = new Set(this.candidates.map(user => String(user.id || user.userId)));
      const keep = this.selectedIds.filter(id => !visibleIds.has(id));
      this.selectedIds = Array.from(new Set(keep.concat(event.detail.value)));
      const users = new Map(this.selectedUsers.concat(this.candidates).map(user => [String(user.id || user.userId), user]));
      this.selectedUsers = this.selectedIds.map(id => users.get(id)).filter(Boolean);
    },
    confirm() {
      if (!this.selectedIds.length || this.selectedIds.length > 500) { uni.showToast({ title:'请选择1至500位用户', icon:'none' }); return; }
      const resolve = this.resolve; this.resolve = null; this.requestId++; this.show = false;
      if (resolve) resolve({ ids:this.selectedIds.slice(), users:this.selectedUsers.slice() });
    },
    cancel() { this.requestId++; this.show = false; const resolve = this.resolve; this.resolve = null; if (resolve) resolve(null); }
  }
};
</script>
<style scoped>
.viewer-users{padding:32rpx;padding-bottom:calc(32rpx + env(safe-area-inset-bottom))}.title{display:block;text-align:center;font-size:30rpx;font-weight:600;margin-bottom:28rpx}.search{display:flex;gap:16rpx;align-items:center}.search input{flex:1;min-width:0;padding:18rpx;background:#f5f6f8;border-radius:10rpx;font-size:26rpx}.search button{margin:0}.summary{display:block;font-size:24rpx;color:#777;margin:20rpx 0}.users{height:48vh}.person{display:flex;align-items:center;padding:24rpx 0;border-bottom:1rpx solid #eee;font-size:28rpx;gap:16rpx}.hint{display:block;padding:28rpx;text-align:center;font-size:25rpx;color:#888}.error{color:#c54141}.confirm{background:#3576f5;color:#fff;font-size:30rpx}
</style>
