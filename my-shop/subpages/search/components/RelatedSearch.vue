<template>
  <view class="related-search">
    <view v-if="error" class="hint" @tap="search">{{error}}，点击重试</view>
    <view v-for="item in rows" :key="String(item.id || item.orderNo)" class="result" @tap="open(item)">
      <text>{{ item.name || '未命名' }}</text><text class="detail">{{ item.orderNo || (kind === 'customers' ? '查看客户店铺 ›' : '进入店铺 ›') }}</text>
    </view>
    <view v-if="loading" class="hint">搜索中…</view>
    <view v-else-if="searched && !rows.length && !error" class="hint">未找到匹配结果</view>
    <view v-if="hasMore && !loading" class="hint" @tap="loadMore">加载更多</view>
  </view>
</template>
<script>
export default {
  props:{kind:String,keyword:String},
  data(){return {rows:[],page:1,total:0,loading:false,error:'',requestId:0,searched:false,query:''};},
  computed:{hasMore(){return this.rows.length<this.total;}},
  watch:{kind(){this.requestId++;this.rows=[];this.total=0;this.loading=false;this.searched=false;this.error='';}},
  beforeDestroy(){this.requestId++;},
  methods:{
    async search(){this.query=String(this.keyword||'').trim();this.page=1;this.rows=[];this.total=0;this.searched=false;this.requestId++;this.loading=false;return this.fetch();},
    async loadMore(){if(this.loading||!this.hasMore)return;this.page++;return this.fetch();},
    async fetch(){
      if(!this.query){uni.showToast({title:'请输入关键词',icon:'none'});return;}
      const requestId=++this.requestId;this.loading=true;this.error='';
      try{
        const res=await this.$get('/user/search/related',{kind:this.kind,keyword:this.query,page:this.page,size:20},{showLoading:false,showError:false});
        if(requestId!==this.requestId)return;
        if(!res||res.code!==200)throw new Error(res&&res.message||'搜索失败');
        const data=res.data||{};this.rows=this.rows.concat(Array.isArray(data.list)?data.list:[]);this.total=Number(data.total)||0;this.searched=true;
      }catch(e){if(requestId===this.requestId){this.error=e.message||'搜索失败';if(this.page>1)this.page--;}}
      finally{if(requestId===this.requestId)this.loading=false;}
    },
    open(item){
      const url=this.kind==='orders'?'/subpages/order/others/orderDetail?orderNo='+encodeURIComponent(item.orderNo):'/subpages/user/user?userId='+encodeURIComponent(item.id);
      uni.navigateTo({url});
    }
  }
};
</script>
<style scoped>
.related-search{background:#fff;border-radius:16rpx;margin:24rpx;padding:0 24rpx}.result{padding:28rpx 0;border-bottom:1rpx solid #eee;font-size:28rpx}.detail{display:block;color:#888;font-size:24rpx;margin-top:12rpx}.hint{text-align:center;color:#777;padding:28rpx;font-size:26rpx}
</style>
