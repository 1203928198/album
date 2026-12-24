/**
 * 同步加速套餐「续费」的纯计算逻辑（需求：新增套餐续费业务逻辑）。
 *
 * ===== 为什么单独抽一个文件 =====
 * 续费最关键也最容易出错的规则是「到期日怎么算」。后端
 * {@code SyncBoostPackageServiceImpl#grantWithPrioritySyncResult}（javaitem，第 158-165 行）的口径是：
 *
 *     newExpire = (现有权益未过期) ? 现有到期时间.plusDays(套餐天数) : now.plusDays(套餐天数)
 *
 * 也就是说：
 *   · 未开通        → 从今天起算
 *   · 已开通且未过期  → 在原到期日上**顺延**，不重置剩余天数
 *   · 已开通但已过期  → 从今天起算（旧权益已失效，不追溯）
 *
 * 前端要把这个口径提前展示给用户看（"续费 N 天，到期时间 Y"），就必须有一套和它**逐字对应**的计算。
 * 抽成纯函数而不是散在 Vue 组件里，原因有三：
 *   1) 可被 node 单测直接调用（项目没有 uni 运行时测试环境，组件里的函数跑不起来）；
 *   2) 口径只有一处，避免页面 A 一种算法、页面 B 另一种；
 *   3) 后端若调整叠加规则，这里改一处即可全局生效。
 *
 * 设计约束：只用 Date/setDate 做日期运算，不引入 dayjs —— 本文件要能在裸 node 下运行。
 */

/** 一天的毫秒数。 */
const ONE_DAY_MS = 24 * 60 * 60 * 1000

/**
 * 把后端返回的到期时间归一成「本地当天 00:00」的 Date。
 *
 * 为什么要归一到 00:00：后端用 LocalDateTime 只按「天」累加
 * （ChronoUnit.DAYS / plusDays），不带时分秒。前端预演若带上时分秒，
 * 会出现"后端显示 10-21、前端算出 10-20 23:47"这种差一天的观感
 * （跨时区或夏令时场景尤其明显）。归一到 00:00 后两边都只比日期，天然对齐。
 *
 * @param {Date|string|number|null|undefined} value 后端 expireTime（可能是 "2026-11-21T10:00:00" / 毫秒 / Date）
 * @returns {Date|null} 无法解析时返回 null（调用方按"未开通"处理）
 */
export function toLocalMidnight(value) {
	if (value === null || value === undefined || value === '') return null
	let date = null
	if (value instanceof Date) {
		date = new Date(value.getTime())
	} else {
		const text = String(value).trim()
		// 形如 "2026-11-21T10:00:00"：按本地时间解析（后端 LocalDateTime 序列化不带时区）
		const isoLocal = text.match(/^(\d{4})-(\d{2})-(\d{2})(?:[T ](\d{2}):(\d{2})(?::(\d{2}))?)?/)
		if (isoLocal) {
			date = new Date(
				Number(isoLocal[1]),
				Number(isoLocal[2]) - 1,
				Number(isoLocal[3]),
				isoLocal[4] ? Number(isoLocal[4]) : 0,
				isoLocal[5] ? Number(isoLocal[5]) : 0,
				isoLocal[6] ? Number(isoLocal[6]) : 0,
				0
			)
		} else {
			const t = Number(text)
			// 纯数字当毫秒时间戳；否则退给 Date 自己解析
			date = isNaN(t) ? new Date(text) : new Date(t)
		}
	}
	if (!date || isNaN(date.getTime())) return null
	date.setHours(0, 0, 0, 0)
	return date
}

/**
 * 给某个日期加 N 天（保持 00:00，跨月/跨年/闰年都安全）。
 *
 * 用 setDate 而不是 `时间 + N * 86400000`：后者在夏令时切换日会算出前一天或后一天
 * （部分时区一年差 1~2 小时），setDate 走的是本地日历运算，与 Java 的 plusDays 语义一致。
 *
 * @param {Date} date 基准日期（已归一到 00:00）
 * @param {number} days 天数（<=0 视为不增加）
 * @returns {Date} 新 Date（不修改入参）
 */
export function addDays(base, days) {
	const result = new Date(base.getTime())
	const n = Number(days)
	if (!isNaN(n) && n > 0) result.setDate(result.getDate() + Math.floor(n))
	result.setHours(0, 0, 0, 0)
	return result
}

/**
 * 判断某个权益是否仍在有效期内。
 *
 * @param {Date|null} expireDate 到期日（00:00）
 * @param {Date|null} [nowDate] 今天（00:00），可注入便于测试；默认取客户端当前日期
 * @returns {boolean} true = 未过期（到期日 >= 今天）。到期日正好是今天也算有效，与后端
 *          {@code gt(now)} 的语义略有差别，这里刻意放宽：后端按时间戳比下一秒就失效，
 *          而 UI 上"今天到期"对用户应仍算有效，避免临期用户看到"已过期"却还能用的割裂感。
 */
export function isGrantActive(expireDate, nowDate) {
	if (!expireDate) return false
	const today = (nowDate instanceof Date && !isNaN(nowDate.getTime()))
		? new Date(nowDate.getTime())
		: new Date()
	today.setHours(0, 0, 0, 0)
	return expireDate.getTime() >= today.getTime()
}

/**
 * 续费后的到期日（核心规则，与后端逐字对应）。
 *
 * @param {{expireTime?: (Date|string|number|null), days?: number}} myGrant
 *        `/sync-boost/my` 返回的当前权益；null/空 = 未开通
 * @param {{days?: number}} pkg 待续费的套餐（{@code sync_boost_package.days}）
 * @param {Date|null} [nowDate] 注入今天，便于测试；默认客户端当前日期
 * @returns {{active: boolean, base: Date, expireDate: Date, extendDays: number, previousExpireDate: Date|null}}
 *          active      = 本次是否构成"续费"（true = 原权益未过期，到期日顺延）
 *          base        = 续费前的到期基准日（未开通/已过期 = 今天）
 *          expireDate  = 续费后的到期日
 *          extendDays  = 实际顺延天数（套餐天数非法时兜底 30 天，与后端默认值一致）
 *          previousExpireDate = 原到期日（未开通为 null）
 */
export function calcRenewExpire(myGrant, pkg, nowDate) {
	const today = (nowDate instanceof Date && !isNaN(nowDate.getTime()))
		? new Date(nowDate.getTime())
		: new Date()
	today.setHours(0, 0, 0, 0)

	// 套餐天数：后端 {@code SyncBoostPackageServiceImpl} 里 overrideDays==null 时取 pkg.days，
	// 都拿不到时默认 30（该处 level 默认 2 / days 默认 30），前端沿用同一兜底值保持观感一致。
	let days = Number(pkg && pkg.days)
	if (!isFinite(days) || days <= 0) days = 30
	days = Math.floor(days)

	const previousExpireDate = toLocalMidnight(myGrant && myGrant.expireTime)
	// 原权益未过期 → 从原到期日顺延；否则从今天起算
	const active = isGrantActive(previousExpireDate, today)
	const base = active ? previousExpireDate : today
	const expireDate = addDays(base, days)

	return {
		active,
		base,
		expireDate,
		extendDays: days,
		previousExpireDate
	}
}

/**
 * 把日期格式化成 "YYYY-MM-DD"。
 *
 * 刻意不用 toISOString()：它带时区偏移，会把本地 00:00 转成 UTC 后可能退回前一天。
 * 这里手工取年月日 + padStart，保证在任何时区都输出"用户看到的那个日期"。
 *
 * @param {Date|null} date
 * @returns {string} 无效输入返回空串
 */
export function formatDateCN(date) {
	if (!date || isNaN(date.getTime())) return ''
	const pad = (n) => (n < 10 ? `0${n}` : String(n))
	return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

/**
 * 续费等级提示文案。
 *
 * 背景：后端 grant() 会用**新套餐的 level 覆盖**旧权益等级
 * （{@code grant.setLevel(pkg.getLevel())}），而不是取较高者。
 * 所以：续费更高等级 → 明确告知升级；续费更低等级 → 明确告知会降级（用户有权选，但不能蒙在鼓里）；
 * 同级 → 无提示。这条口径由 2026-10-21 甲方确认："续费等级按所选套餐 level 覆盖，允许混搭但明确提示"。
 *
 * @param {number|null|undefined} currentLevel 当前等级（未开通传 null）
 * @param {number|null|undefined} nextLevel 所选套餐等级
 * @returns {string} 需要展示的文案；无需提示时返回空串
 */
export function pickRenewLevelTip(currentLevel, nextLevel) {
	const cur = Number(currentLevel)
	const next = Number(nextLevel)
	if (!next || isNaN(next)) return ''
	if (!cur || isNaN(cur)) return ''
	if (next === cur) return ''
	return next > cur ? '（等级将提升）' : '（等级将调整为所选套餐等级）'
}

/**
 * 汇总「续费后」的展示文案（供页面底部一行预演使用）。
 *
 * @param {{level?:number, expireTime?:*} | null} myGrant `/sync-boost/my` 的当前权益
 * @param {{name?:string, days?:number, level?:number} | null} pkg 所选套餐
 * @param {Date|null} [nowDate] 注入今天，便于测试
 * @returns {{active:boolean, expireText:string, levelTip:string, extendDays:number}}
 *          active     = 本次是续费（true）还是开通（false）
 *          expireText = "有效期至 YYYY-MM-DD"
 *          levelTip   = 等级提示（见 pickRenewLevelTip，可能为空串）
 */
export function buildRenewPreview(myGrant, pkg, nowDate) {
	const calc = calcRenewExpire(myGrant, pkg, nowDate)
	return {
		active: calc.active,
		expireText: `有效期至 ${formatDateCN(calc.expireDate)}`,
		levelTip: pickRenewLevelTip(myGrant && myGrant.level, pkg && pkg.level),
		extendDays: calc.extendDays
	}
}
