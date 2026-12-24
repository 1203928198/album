// 页面显示通过 prop 通知组件，避开生命周期保留名和首次 ref 尚未就绪的时序。
function cartContent(page) {
  const ref = page.$refs && page.$refs.cartContent;
  return ref && (ref.$vm || ref);
}

export default {
  data() {
    return { cartPageShowVersion: 0 };
  },
  onShow() {
    this.cartPageShowVersion += 1;
  },
  // #ifdef MP-WEIXIN
  onHide() {
    const content = cartContent(this);
    if (content && typeof content.suspendMiniProgramSession === 'function') content.suspendMiniProgramSession();
  },
  // #endif
  onShareAppMessage(res) {
    const content = cartContent(this);
    if (content && typeof content.handleShareAppMessage === 'function') {
      return content.handleShareAppMessage(res);
    }
  },
  methods: {
    async refreshData() {
      try {
        const content = cartContent(this);
        if (content && typeof content.refreshData === 'function') {
          await content.refreshData();
        }
      } finally {
        uni.stopPullDownRefresh();
      }
    }
  }
};
