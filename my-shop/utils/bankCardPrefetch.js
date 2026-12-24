// 钱包页预加载列表，进入银行卡页面时再查询；只保存在内存中。
let cards = null;
let pending = null;

export function readBankCardsPrefetch() {
	return cards;
}

export function invalidateBankCardsPrefetch() {
	cards = null;
	pending = null;
}

export function loadBankCardsPrefetch(get) {
	if (pending) return pending;
	pending = (async () => {
		try {
			const res = await get('/wallet/bankcards', {}, { showLoading: false });
			if (!res || res.code !== 200 || !Array.isArray(res.data)) {
				throw new Error((res && res.message) || '银行卡加载失败');
			}
			cards = res.data;
			return cards;
		} finally {
			pending = null;
		}
	})();
	return pending;
}
