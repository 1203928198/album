export default {
  props: {storefrontMode:{type:Boolean,default:false}},
  data() { return { storefrontProfileSettled:false }; },
  computed: {
    storefrontHeaderPending() {
      return this.storefrontMode && !this.userInfoReady && !this.shopHomeReady && !this.storefrontProfileSettled;
    },
    storefrontMetrics() {
      return [
        {label:'上新',value:this.pushStatus && this.pushStatus.todayDynamicCount},
        {label:'总数',value:this.pushStatus && this.pushStatus.totalDynamicCount},
        {label:'人气',value:this.shopVisitCount}
      ].map(item=>({...item,value:item.value == null || item.value === '' ? '—' : item.value}));
    }
  },
  methods: {
    onStorefrontAction(action) {
      if(action==='share') return this.shareShop();
      if(action==='decorate') return this.decorateShop();
      if(action==='search') return this.handlesearchs();
      if(action==='photo') return this.photoSearch();
    }
  }
};
