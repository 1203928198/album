/**
 * 分享落地页「自动关注分享者」公共实现。
 *
 * <p>把店铺页（`subpages/user/user.vue` 的 tryAutoFollowFromShare）和商品详情页
 * （`productDetail.vue` 的 processAutoFollow）里已经跑通的逻辑抽出来一份，
 * 供其他分享落地页（首页动态等）复用，避免每个页面各写一遍。</p>
 *
 * <p>行为：进入分享落地页 → 解析出分享者 userId → 已登录且不是自己 → 查关注状态 →
 * 未关注则自动关注。未登录时不做绑定（由 App.vue 登录流程按 fx_user_id 兜底）。</p>
 *
 * <p>所有分支都会打 `[自动关注]` 前缀的日志，便于在开发者工具 Console / vConsole 里核对。</p>
 */
import { getShareShopUserId } from '@/utils/shareShopSession.js';
import { getCurrentUserId } from '@/utils/contact.js';

const LOG_TAG = '[自动关注]';

/** 同一次运行内已处理过的目标，避免重复请求 */
const handledTargets = Object.create(null);

function toStringSafe(value) {
	if (value === undefined || value === null) return '';
	return String(value).trim();
}

/**
 * 解析分享者的 userId。
 *
 * @param {Object} options
 * @param {String|Number} [options.ownerUserId] 页面已知的店主 id（优先级最高）
 * @returns {String} 取不到时返回空串
 */
export function resolveShareOwnerUserId(options = {}) {
	const explicit = toStringSafe(options.ownerUserId);
	if (explicit) return explicit;
	const fromSession = toStringSafe(getShareShopUserId());
	if (fromSession) return fromSession;
	return toStringSafe(uni.getStorageSync('fx_user_id'));
}

/**
 * 复用现成的自动关注逻辑。
 *
 * @param {Object} request 分别提供 get、post 请求函数，查询状态与执行关注不能共用 POST
 * @param {Object} [options]
 * @param {String|Number} [options.ownerUserId] 店主 id
 * @param {String} [options.source] 日志里标注来源，例如 'share-home'
 * @returns {Promise<Boolean>} 是否真的发起了关注
 */
export async function tryAutoFollowFromShare(request, options = {}) {
	const source = toStringSafe(options.source) || 'unknown';
	if (!request || typeof request.get !== 'function' || typeof request.post !== 'function') {
		console.log(`${LOG_TAG} 跳过：请求函数不可用（${source}）`);
		return false;
	}

	const ownerUserId = resolveShareOwnerUserId(options);
	if (!ownerUserId) {
		console.log(`${LOG_TAG} 跳过：不是分享进入或拿不到分享者 id（${source}）`);
		return false;
	}

	const token = uni.getStorageSync('token');
	if (!token) {
		console.log(`${LOG_TAG} 跳过：未登录，暂不关注（${source}）目标 userId=${ownerUserId}`);
		return false;
	}

	const currentUserId = toStringSafe(getCurrentUserId());
	if (currentUserId && currentUserId === ownerUserId) {
		console.log(`${LOG_TAG} 跳过：分享的是自己（${source}）userId=${ownerUserId}`);
		return false;
	}

	const handledKey = `${ownerUserId}_${currentUserId}`;
	if (handledTargets[handledKey]) {
		console.log(`${LOG_TAG} 跳过：本次已处理（${source}）userId=${ownerUserId}`);
		return false;
	}

	try {
		const checked = await request.get(`/user/follow/check/${ownerUserId}`, {}, {
			showLoading: false,
			showError: false
		});
		const followed = !!(checked && (checked.data === true || (checked.data && checked.data.followed)));
		if (followed) {
			handledTargets[handledKey] = true;
			console.log(`${LOG_TAG} 无需关注：已经关注过（${source}）userId=${ownerUserId}`);
			return false;
		}

		handledTargets[handledKey] = true;
		const result = await request.post(`/user/follow/${ownerUserId}/yes`, {}, {
			showLoading: false,
			showError: false
		});
		const ok = !!(result && (result.success === true || result.code === 200));
		if (ok) {
			console.log(`${LOG_TAG} 成功：已自动关注（${source}）userId=${ownerUserId}`);
		} else {
			console.warn(`${LOG_TAG} 失败：关注接口未返回成功（${source}）userId=${ownerUserId}`, result);
		}
		return ok;
	} catch (error) {
		console.warn(`${LOG_TAG} 失败：请求异常（${source}）userId=${ownerUserId}`, error);
		return false;
	}
}

/** 清掉「已处理」记录（例如切换到另一个店铺时） */
export function resetAutoFollowRecord() {
	Object.keys(handledTargets).forEach(key => {
		delete handledTargets[key];
	});
}

export default {
	resolveShareOwnerUserId,
	tryAutoFollowFromShare,
	resetAutoFollowRecord
};
