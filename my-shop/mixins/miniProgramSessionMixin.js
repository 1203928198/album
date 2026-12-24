// #ifdef MP-WEIXIN
import { ensureMiniProgramSession, hasMiniProgramSession } from '@/utils/miniProgramSession.js';

export function createMiniProgramSessionMixin(load, clear) {
  return {
    created() {
      this.miniProgramAuthPending = true;
      this._miniSessionVisible = false;
      this._miniSessionGeneration = 0;
      this._miniSessionHandlers = {
        MINI_PROGRAM_SESSION_PENDING: () => {
          if (!this._miniSessionVisible) return;
          this.miniProgramAuthPending = true;
          this.showLoginGuide = false;
        },
        MINI_PROGRAM_SESSION_SETTLED: ({ authenticated }) => {
          if (!this._miniSessionVisible || this._miniPageAuthPromise) return;
          this.applyMiniProgramSession(authenticated, !this._miniSessionAuthenticated);
        },
        AUTH_READY: () => {
          if (!this._miniSessionVisible || this._miniPageAuthPromise) return;
          this.applyMiniProgramSession(hasMiniProgramSession(), !this._miniSessionAuthenticated);
        },
        SHOW_LOGIN_POPUP: () => {
          if (!this._miniSessionVisible) return;
          this._miniGlobalLoginGuideShown = true;
          this.showLoginGuide = false;
        }
      };
      Object.keys(this._miniSessionHandlers).forEach(name => uni.$on(name, this._miniSessionHandlers[name]));
    },
    onHide() { this.suspendMiniProgramSession(); },
    beforeDestroy() {
      this.suspendMiniProgramSession();
      Object.keys(this._miniSessionHandlers || {}).forEach(name => uni.$off(name, this._miniSessionHandlers[name]));
    },
    methods: {
      applyMiniProgramSession(authenticated, refresh) {
        this.miniProgramAuthPending = false;
        this._miniSessionAuthenticated = authenticated;
        this.checkLoginStatus();
        if ('isLoggedIn' in this) this.isLoggedIn = authenticated;
        if (authenticated) {
          this._miniGlobalLoginGuideShown = false;
          if (refresh) load.call(this);
        } else {
          clear.call(this);
          if (this._miniGlobalLoginGuideShown) this.showLoginGuide = false;
        }
      },
      prepareMiniProgramSession() {
        this._miniSessionVisible = true;
        if (this._miniPageAuthPromise) return this._miniPageAuthPromise;
        const generation = ++this._miniSessionGeneration;
        this.miniProgramAuthPending = true;
        this.showLoginGuide = false;
        const promise = ensureMiniProgramSession().then(authenticated => {
          if (!this._miniSessionVisible || generation !== this._miniSessionGeneration) return false;
          this.applyMiniProgramSession(authenticated, true);
          return authenticated;
        }).finally(() => { if (this._miniPageAuthPromise === promise) this._miniPageAuthPromise = null; });
        this._miniPageAuthPromise = promise;
        return promise;
      },
      suspendMiniProgramSession() {
        this._miniSessionVisible = false;
        this._miniSessionGeneration++;
        this._miniPageAuthPromise = null;
      },
      completeMiniProgramLogin() {
        this.showLoginGuide = false;
        this.applyMiniProgramSession(hasMiniProgramSession(), !this._miniSessionAuthenticated);
      }
    }
  };
}
// #endif
