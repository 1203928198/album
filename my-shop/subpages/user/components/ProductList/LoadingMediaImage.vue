<template>
  <view class="loading-media-image">
    <view class="media-image-placeholder" :class="{ 'media-image-placeholder--loading':src && !hasError && !loaded, 'media-image-placeholder--hidden':loaded && !hasError }" aria-hidden="true"></view>
    <image v-if="src && !failed" :key="requestId" class="media-image-content" :class="{ 'media-image-content--loaded':loaded && !hasError }"
      :src="src" :mode="mode" :lazy-load="lazyLoad" :fade-show="false" :data-request-id="requestId"
      @load="handleLoad" @error="handleError" />
    <view v-if="hasError" class="media-image-retry" @tap.stop="retry"><text>点击重试</text></view>
  </view>
</template>
<script>
export default {
  name:'LoadingMediaImage',
  options:{virtualHost:true},
  props:{ src:{type:String,default:''}, failed:{type:Boolean,default:false}, mode:{type:String,default:'aspectFill'}, lazyLoad:{type:Boolean,default:true} },
  data(){return {loaded:false,loadFailed:false,requestId:0};},
  computed:{hasError(){return this.failed || this.loadFailed;}},
  watch:{src:{immediate:true,handler(){this.resetRequest();}}},
  methods:{
    resetRequest(){this.requestId++;this.loaded=false;this.loadFailed=false;},
    isCurrentRequest(event){
      const target=event && (event.currentTarget || event.target);
      return !!target && Number((target.dataset || {}).requestId)===this.requestId;
    },
    handleLoad(event){
      if(!this.isCurrentRequest(event))return;
      this.loaded=true;this.loadFailed=false;this.$emit('load',event);
    },
    handleError(event){
      if(!this.isCurrentRequest(event))return;
      this.loaded=false;this.loadFailed=true;this.$emit('error',event);
    },
    retry(){this.resetRequest();this.$emit('retry');}
  }
};
</script>
<style scoped>
.loading-media-image { position:relative; display:block; width:100%; height:100%; overflow:hidden; }
.media-image-placeholder { position:absolute; top:0; right:0; bottom:0; left:0; background:#f1f3f5; opacity:1; transition:opacity 150ms ease-out; pointer-events:none; }
.media-image-placeholder--loading { animation:media-image-breathe 1.8s ease-in-out infinite; }
.media-image-placeholder--hidden { opacity:0; }
.media-image-content { position:absolute; top:0; left:0; display:block; width:100%; height:100%; opacity:0; transition:opacity 150ms ease-out; }
.media-image-content--loaded { opacity:1; }
.media-image-retry { position:absolute; top:0; right:0; bottom:0; left:0; display:flex; align-items:center; justify-content:center; color:#9299a3; font-size:20rpx; }
@keyframes media-image-breathe { 0%,100% { opacity:1; } 50% { opacity:.55; } }
@media (prefers-reduced-motion:reduce) { .media-image-placeholder { animation:none; transition:none; } .media-image-content { transition:none; } }
</style>
