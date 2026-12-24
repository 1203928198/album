import Vue from "vue";
import Vuex from "vuex";
import address from "./modules/address";
import appState from "./modules/appState";

Vue.use(Vuex);

const store = new Vuex.Store({
  state: {
    isSeller: true,
    /*
     * 【2026-10-26 新增】「本地买卖家身份」是否已与服务端权威身份对齐过一次。
     *
     * 为什么需要这个标记：
     *   isSeller 的默认值是 true（卖家），而全仓**没有任何一处**在冷启动后从服务端恢复它；
     *   服务端权威身份在 sys_user_pref.view_mode（由「我的 → 切换买家/切换卖家」写入）。
     *   两者一旦不一致，就会出现甲方 2026-10-26 反馈的现象：我的页按卖家渲染，
     *   而「信箱 → 官方通知」按服务端 view_mode=buy 过滤，只给买家公告，看起来像“没做区分”。
     *
     * 用途：只用于「首次进入时同步一次」，避免每个页面都打一次 GET /user/view-mode；
     *       切换身份成功后也会置 true。
     */
    sellerStatusSynced: false,
    statusMap: {
      '待付款': "待付款",
      '待发货': "待发货",
      '已发货': "已发货",
      '已完成': "已完成",
      '已取消': "已取消",
    },
    // ✅ 生产修复: 移除Mock数据，订单列表应从后端API加载
    orderList: [],
    // 在线聊天开关状态（默认关闭）
    chatEnabled: uni.getStorageSync('chat_enabled') === true,
    // VIP状态
    isVip: false,
  },
  getters: {
    // 聊天按钮实际可见性：用户开启了聊天 且 VIP 有效
    isChatVisible(state) {
      return state.chatEnabled && state.isVip;
    },
  },
  mutations: {
    resetAccountState(state) {
      state.isSeller = true;
      state.isVip = false;
      state.chatEnabled = false;
      state.orderList = [];
    },
    // 设置商家身份
    setIsSeller(state, payload) {
      state.isSeller = payload;
    },
    // 【2026-10-26 新增】标记「本地身份已与服务端对齐」，见 state.sellerStatusSynced 的说明
    setSellerStatusSynced(state, payload) {
      state.sellerStatusSynced = !!payload;
    },
    // 设置聊天开关状态
    setChatEnabled(state, payload) {
      state.chatEnabled = payload;
    },
    // 设置VIP状态
    setIsVip(state, payload) {
      state.isVip = payload;
    },
  },
  actions: {
    /**
     * 【2026-10-26 新增】把「买卖家身份」推送到服务端偏好 sys_user_pref.view_mode。
     *
     * 为什么单独抽出来：切换按钮（toggleSellerStatus）和按身份过滤的页面自愈
     * （ensureSellerStatusConsistent）都要写这个值，两处必须同一套“重试 + 成功判定”逻辑，
     * 否则很容易一处成功、一处静默失败。
     *
     * 后端语义（UserViewModeController#switchViewMode）：POST /user/view-mode {mode:'buy'|'sell'}，
     * 非 sell 一律落成 buy。注意该接口**只在 Java 侧按服务端身份生效**：/public/announcements
     * 对已登录用户会忽略前端传的 audience、只认这里写下的 view_mode。
     *
     * @param {Boolean} isSeller true=卖家(sell)，false=买家(buy)
     * @returns {Promise<Boolean>} true=服务端已确认成功；false=未登录/请求失败/业务码非 200
     */
    async pushSellerStatus({ commit }, isSeller) {
      const token = uni.getStorageSync('token');
      // 未登录时后端会 401，没有任何可写的身份，交给调用方按本地意图兜底即可
      if (!token || !Vue.prototype.$post) return false;
      const mode = isSeller ? 'sell' : 'buy';
      // 最多两次：第一次失败多为瞬时网络抖动；两次都失败才认为“没同步成功”
      for (let attempt = 0; attempt < 2; attempt++) {
        try {
          const res = await Vue.prototype.$post('/user/view-mode', { mode }, {
            showLoading: false,
            showError: false
          });
          if (res && (res.code === 200 || res.success)) {
            commit('setSellerStatusSynced', true);
            return true;
          }
          console.warn('[store] 推送买卖家身份返回非成功码:', res && res.code, res && res.message);
        } catch (e) {
          console.error(`[store] 推送买卖家身份失败（第 ${attempt + 1} 次）:`, e);
        }
      }
      return false;
    },

    /**
     * 【2026-10-26 重写】切换商家身份（我的页「切换买家 / 切换卖家」按钮）。
     *
     * 【原实现的问题】先把本地 isSeller 改掉，再“发出去就不管”地 POST 一次，失败只 console.error：
     *   → 界面已经变成卖家，服务端 view_mode 仍是 buy；
     *   → 官方通知按服务端过滤，继续返回买家公告。这就是甲方 2026-10-26 实测到的
     *     「切到卖家后官方通知里还是买家公告」（服务端 sys_user_pref.view_mode 当时仍为 buy）。
     *
     * 【现实现】乐观更新 + 等待服务端确认 + 失败回滚：
     *   1) 先 commit 本地，按钮文案/页面区块立即响应（不牺牲手感）；
     *   2) await 推送结果（含一次重试），成功则保持；
     *   3) 失败则回滚到切换前的身份并 toast 提示 —— 宁可“没切成功但提示了”，
     *      也不要留下“界面是卖家、数据是买家”的错位状态。
     *
     * @param {Boolean} status 目标身份 true=卖家
     * @returns {Promise<Boolean>} true=切换已生效（本地与服务端一致）
     */
    async toggleSellerStatus({ state, commit, dispatch }, status) {
      const nextIsSeller = !!status;
      const previousIsSeller = !!state.isSeller;
      if (nextIsSeller === previousIsSeller) return true; // 幂等：重复点同一个方向不做无谓请求
      commit('setIsSeller', nextIsSeller);
      const ok = await dispatch('pushSellerStatus', nextIsSeller);
      if (ok) return true;
      commit('setIsSeller', previousIsSeller);
      uni.showToast({ title: '身份切换未同步，请重试', icon: 'none' });
      return false;
    },

    /**
     * 【2026-10-26 新增】从服务端恢复买卖家身份（冷启动/切账号后的第一次对齐）。
     *
     * 为什么必须有：state.isSeller 默认 true（卖家），此前没有任何地方从服务端恢复，
     * 于是买家冷启动后「我的」页按卖家渲染，而官方通知按 view_mode=buy 过滤 —— 自相矛盾。
     * 这里以服务端为权威（GET /user/view-mode），只同步一次（sellerStatusSynced 缓存），
     * 需要强制刷新时传 { force: true }。
     *
     * @param {Object} options { force: Boolean }
     * @returns {Promise<Boolean>} 对齐后的身份 true=卖家
     */
    async syncSellerStatusFromServer({ state, commit }, options = {}) {
      const force = options && options.force === true;
      if (state.sellerStatusSynced && !force) return !!state.isSeller;
      const token = uni.getStorageSync('token');
      if (!token || !Vue.prototype.$get) return !!state.isSeller;
      try {
        const res = await Vue.prototype.$get('/user/view-mode', {}, {
          showLoading: false,
          showError: false
        });
        if (res && (res.code === 200 || res.success)) {
          // 后端返回 Result<String>：'buy' | 'sell'；从未设置过偏好时为 null
          const mode = res.data;
          if (mode === 'sell' || mode === 'buy') {
            commit('setIsSeller', mode === 'sell');
          } else {
            // 空值：后端 resolveAudience 也会落到买家(1)，这里保持一致，避免两端再度错位
            commit('setIsSeller', false);
          }
          commit('setSellerStatusSynced', true);
        }
      } catch (e) {
        // 读取失败不阻断页面：保持当前本地值，下次进入再试
        console.warn('[store] 读取服务端买卖家身份失败:', e);
      }
      return !!state.isSeller;
    },

    /**
     * 【2026-10-26 新增】确保「本地身份」与「服务端身份」一致，返回最终身份。
     *
     * 使用方：按身份过滤数据的页面（信箱「官方通知」列表、官方通知未读角标）。
     *
     * 规则（顺序很重要）：
     *   1) 未登录 → 直接用本地身份（后端对未登录请求按前端传入的 audience 过滤）；
     *   2) **本进程还没与服务端对齐过**（sellerStatusSynced=false，例如冷启动直接进信箱）→
     *      先做一次强制对齐，并且**以服务端为准、不做自愈**：
     *      isSeller 的初始值是 true（卖家），只是兜底默认值，把这种默认值写回服务端会
     *      把买家的偏好改成卖家。这一步是本次修复的“防误写”边界；
     *   3) 已对齐过 → 再比对：不一致说明切换请求没落到服务端（用户刚点过）→
     *      以“本地意图”为准补推一次（自愈）；
     *   4) 补推失败 → 把本地回滚成服务端值并返回服务端值，保证“界面身份 = 数据过滤口径”。
     *
     * @returns {Promise<Boolean>} true=卖家，false=买家
     */
    async ensureSellerStatusConsistent({ state, commit, dispatch }) {
      const token = uni.getStorageSync('token');
      if (!token || !Vue.prototype.$get) return !!state.isSeller;
      // 2) 首次对齐：服务端权威，绝不用本地默认值回写服务端
      if (!state.sellerStatusSynced) {
        const hydrated = await dispatch('syncSellerStatusFromServer', { force: true });
        return !!hydrated;
      }
      let serverIsSeller = null;
      try {
        const res = await Vue.prototype.$get('/user/view-mode', {}, {
          showLoading: false,
          showError: false
        });
        if (res && (res.code === 200 || res.success)) {
          serverIsSeller = String(res.data || '') === 'sell';
          commit('setSellerStatusSynced', true);
        }
      } catch (e) {
        console.warn('[store] ensureSellerStatusConsistent 读取身份失败:', e);
      }
      // 读不到服务端身份：保持本地意图（等价于旧的“本地兜底”行为）
      if (serverIsSeller === null) return !!state.isSeller;
      if (serverIsSeller === !!state.isSeller) return !!state.isSeller;
      // 不一致 → 按本地意图自愈
      const healed = await dispatch('pushSellerStatus', !!state.isSeller);
      if (healed) return !!state.isSeller;
      // 自愈失败 → 跟随服务端，避免界面与数据再次错位
      commit('setIsSeller', serverIsSeller);
      return serverIsSeller;
    },
    // 同步VIP状态到聊天开关：VIP过期时自动关闭聊天
    async syncChatWithVip({ commit, state }) {
      try {
        const token = uni.getStorageSync('token');
        if (!token) return;
        if (!Vue.prototype.$get) return;
        const res = await Vue.prototype.$get('/membership/status', {}, { showLoading: false });
        if (res && res.code === 200 && res.data) {
          const isVip = !!res.data.isVip;
          commit('setIsVip', isVip);
          // VIP过期 且 聊天开关是开着的 → 自动关闭
          if (!isVip && state.chatEnabled) {
            commit('setChatEnabled', false);
            uni.setStorageSync('chat_enabled', false);
          }
        }
      } catch (e) {
        console.error('[store] syncChatWithVip 失败:', e);
      }
    },
  },
  modules: {
    address,
    appState,
  },
});

export default store;
