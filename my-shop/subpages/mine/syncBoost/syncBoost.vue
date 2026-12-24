<template>
	<view class="boost-container">
		<!--
			我的加速状态（需求：新增套餐续费业务逻辑）
			续费口径（2026-10-21 甲方确认）：已开通且未过期 → 在原到期日上顺延，不重置剩余天数；
			已过期 → 从今天起算。这里除了展示状态，还要把"当前是续费还是开通"讲清楚，
			否则用户不知道再买一次是延长还是覆盖。
		-->
		<view class="boost-overview">
			<view class="overview-label">当前同步加速</view>
			<view class="overview-value" v-if="hasActiveBoost">
				<text class="boost-name">{{ myBoost.levelText || '已开通' }}</text>
				<text class="boost-expire" v-if="myBoost.expireTime">有效期至 {{ myBoost.expireTime }}</text>
				<text class="boost-expire" v-else>购买后您的商品向量同步将优先处理</text>
			</view>
			<view class="overview-value" v-else>
				<text class="boost-name">未开通</text>
				<text class="boost-expire">购买加速后同步更快，先人一步</text>
			</view>
			<view class="boost-free-tip" v-if="hasActiveBoost && myBoost.remainingDays != null">
				剩余 {{ myBoost.remainingDays }} 天 · 续费可叠加时长
			</view>
		</view>

		<view class="section-header">
			<text class="section-title">选择加速套餐</text>
		</view>

		<view class="package-list">
			<view class="package-card" v-for="(item, index) in packages" :key="item.id"
				:class="{ selected: selectedIndex === index }" @click="selectedIndex = index">
				<view class="selected-icon" v-if="selectedIndex === index">
					<u-icon name="checkmark-circle-fill" size="40" color="#FF9500"></u-icon>
				</view>
				<view class="card-top">
					<text class="package-name">{{ item.name }}</text>
					<view class="package-level-tag">
						<text>{{ item.levelText || ('Lv' + (item.level || 1)) }}</text>
					</view>
				</view>
				<view class="card-bottom">
					<view class="package-price">
						<text class="price-symbol">¥</text>
						<text class="price-num">{{ formatPrice(item.priceYuan) }}</text>
					</view>
					<view class="package-days">
						<text>{{ item.days || 30 }}天</text>
					</view>
				</view>
				<view class="package-desc" v-if="item.remark">
					<text>{{ item.remark }}</text>
				</view>
				<view class="package-desc" v-else>
					<text>同步任务优先处理 · 快人一步</text>
				</view>
			</view>

			<view class="empty-state" v-if="packages.length === 0 && !loading">
				<text class="empty-text">暂无可购买的加速套餐</text>
			</view>
		</view>

		<!--
			【2026-11-02 调整｜甲方要求】原「加速效果说明」（性能/速度分项）与「购买说明」
			（续费/退款条款）两块整体下线，改为这一张「为什么要购买加速套餐」说明卡，
			文案由甲方提供（按截图逐字落地）。
			按确认口径：旧两块在模板里直接删除（git 历史可回溯），原「虚拟商品不支持退款」
			等条款本次也不保留。

			为什么这样写：真实机制是购买后写入加速优先队列（vector_sync_priority_user），
			worker 认领任务时按「是否加速用户 → 加速级别 → 任务先后」排序，本质是排队顺序
			更靠前。因此只说「单独专享同步 / 档次越高越快 / 高峰期最明显」，不写具体倍数、
			秒数（无法保证，写死会变成承诺）。
		-->
		<view class="why-section">
			<view class="why-header">
				<!-- 图标与截图一致，直接用文字 emoji，不额外引静态图片，避免 404/包体增加 -->
				<text class="why-icon">🔍</text>
				<text class="why-title">为什么要购买加速套餐</text>
			</view>
			<!-- 先讲清「图片必须先上传到搜图机器、高峰期要排队」，用户才理解加速在加速什么 -->
			<text class="why-paragraph">买家图片搜款找货，需要先把你的商品图片传到阿里云搜图机器。</text>
			<text class="why-paragraph">上新高峰期图片量大，图片需要排队上传。</text>
			<!-- 三条收益点：check 用 text 而不是 u-icon，保证与甲方截图完全一致 -->
			<view class="why-points">
				<view class="why-point">
					<text class="why-check">✅</text>
					<text class="why-point-text">购买套餐，为你单独专享同步商品图片，买家更快搜到你的商品</text>
				</view>
				<view class="why-point">
					<text class="why-check">✅</text>
					<text class="why-point-text">套餐档次越高，同步速度越快</text>
				</view>
				<view class="why-point">
					<text class="why-check">✅</text>
					<text class="why-point-text">上新高峰期加速效果最突出</text>
				</view>
			</view>
			<!-- 收口说明：截图里是灰字 + 左侧竖线，用 border-left 实现，不额外加图片 -->
			<view class="why-note">
				<text class="why-note-text">说明：购买套餐后，你的商品图片会单独专享同步通道处理。</text>
			</view>
		</view>

		<view class="bottom-action" v-if="packages.length > 0">
			<!--
				续费预演（需求：新增套餐续费业务逻辑）
				在点支付之前就把"续费多少天、到期变成哪天、等级会不会变"告诉用户。
				数据来自 utils/syncBoostRenew.js，与后端 grant() 的 plusDays 口径逐字对应，
				避免用户付完钱才发现预期不一致。
			-->
			<view class="renew-preview" v-if="renewPreview && selectedPackage">
				<text class="renew-preview-main">
					{{ renewPreview.active ? '续费' : '开通' }} {{ renewPreview.extendDays }} 天，{{ renewPreview.expireText }}
				</text>
				<text class="renew-preview-tip" v-if="renewPreview.levelTip">{{ renewPreview.levelTip }}</text>
			</view>
			<view class="buy-btn" :class="{ disabled: purchasing || confirming }" @click="handlePurchase">
				<!-- 已开通 → 「立即续费」；未开通 → 「立即购买」。文案是续费功能最直接的可感知入口 -->
				<text v-if="!purchasing && !confirming">{{ hasActiveBoost ? '立即续费' : '立即购买' }} ¥{{ selectedPackage ? formatPrice(selectedPackage.priceYuan) : '' }}</text>
				<text v-else>{{ confirming ? '确认支付结果...' : '支付中...' }}</text>
			</view>
		</view>
	</view>
</template>

<script>
import { getSyncBoostPackages, getMySyncBoost } from '@/api/syncBoost.js'
import env from '@/config/env.js'
import { launchAppMiniProgramPage } from '@/utils/paymentBridge.js'
// 续费到期日/等级提示的纯计算（与后端 grant() 的 plusDays 口径一致，见 utils/syncBoostRenew.js）
// 未导入 formatDateCN：本页展示的到期日已由 buildRenewPreview 内部按 "YYYY-MM-DD" 生成，
// 再引入它只在 import 行出现一次，属于无调用死引用。
import { buildRenewPreview, isGrantActive, toLocalMidnight } from '@/utils/syncBoostRenew.js'

// 支付结果兜底参数（关键：不能因为微信没回调就永远停在“支付中...”）
// 1) PAY_RESULT_TIMEOUT_MS：等微信 requestVirtualPayment 的 success/fail 回调的上限。
//    微信开发者工具「沙箱支付调试」下这两个回调都可能不返回，到时必须自己走查单兜底。
const PAY_RESULT_TIMEOUT_MS = 60 * 1000
// 2) 轮询上限与间隔：总时长封顶，避免无限轮询。
const POLL_INTERVAL_MS = 1500
const POLL_TIMEOUT_MS = 90 * 1000
// 3) 每 N 次轮询带一次 activeQuery=1：让后端去微信主动查单（避免每次都打微信接口）。
const ACTIVE_QUERY_EVERY = 3

export default {
	data() {
		return {
			loading: false,
			purchasing: false,
			confirming: false,
			myBoost: null,
			packages: [],
			selectedIndex: 0,
			pollTimer: null,
			payCallbackTimer: null,
			miniProgramPayReturnHandler: null,
			lastHandledMiniProgramPaySignature: ''
		}
	},
	computed: {
		selectedPackage() {
			if (this.packages.length === 0) return null
			return this.packages[this.selectedIndex]
		},
		/**
		 * 当前是否持有"未过期"的加速权益。
		 *
		 * 不能只判 myBoost 是否存在：后端 /sync-boost/my 用的是 `expireTime > now`，
		 * 理论上不会返回已过期的记录，但前端必须自己做一次兜底判断
		 * （isGrantActive），否则一旦接口口径变化或本地时间偏差，
		 * 界面会把已失效的权益显示成"已开通"，用户就会以为再买一次是白续费。
		 * 这里同时要求 expireTime 能解析成功，解析失败一律按未开通处理（保守）。
		 */
		hasActiveBoost() {
			const expireDate = toLocalMidnight(this.myBoost ? this.myBoost.rawExpireTime : null)
			return isGrantActive(expireDate)
		},
		/**
		 * 续费预演文案（"续费 N 天，有效期至 X" + 等级提示）。
		 *
		 * 依赖 myBoost + selectedPackage，任一侧变化都会自动重算：
		 * 用户切换套餐卡片时，底部这行立刻跟着变，不需要再点一次。
		 * 无选中套餐时返回 null，由模板隐藏整行。
		 */
		renewPreview() {
			if (!this.selectedPackage) return null
			return buildRenewPreview({
				expireTime: this.myBoost ? this.myBoost.rawExpireTime : null,
				level: this.myBoost ? this.myBoost.level : null
			}, this.selectedPackage)
		},
		/**
		 * 续费预演文案（"续费 N 天，有效期至 X" + 等级提示）。
		 *
		 * 依赖 myBoost + selectedPackage，任一侧变化都会自动重算：
		 * 用户切换套餐卡片时，底部这行立刻跟着变，不需要再点一次。
		 * 无选中套餐时返回 null，由模板隐藏整行。
		 */
		renewPreview() {
			if (!this.selectedPackage) return null
			return buildRenewPreview({
				expireTime: this.myBoost ? this.myBoost.rawExpireTime : null,
				level: this.myBoost ? this.myBoost.level : null
			}, this.selectedPackage)
		},
		/**
		 * 支付成功后的标题与副标题。
		 *
		 * 刻意**不**在 loadData() 之后重新计算，而是用 hasActiveBoost/renewPreview 的当前值
		 * （＝用户点「立即续费」那一刻的快照）：这次操作到底是"续费"还是"开通"，
		 * 应该由用户下单时的状态决定，而不是由接口返回后异步变化的状态决定。
		 * 否则 loadData 慢一点，续费用户可能看到"购买成功"，语义就错了。
		 */
		paySuccessContent() {
			const pkg = this.selectedPackage
			const preview = this.renewPreview || buildRenewPreview(null, pkg)
			const expire = preview && preview.expireText ? preview.expireText.replace('有效期至 ', '') : ''
			if (this.hasActiveBoost) {
				return expire
					? `续费成功，加速权益已延长至 ${expire}`
					: '续费成功，您的商品向量同步将继续优先处理'
			}
			return expire
				? `购买成功，加速已生效至 ${expire}，您的商品向量同步将优先处理`
				: '同步加速已生效，您的商品向量同步将优先处理'
		}
	},
	onLoad() {
		this.miniProgramPayReturnHandler = (payload = {}) => {
			this.handleMiniProgramPayReturn(payload)
		}
		uni.$on('MINI_PROGRAM_PAY_RETURN', this.miniProgramPayReturnHandler)
	},
	onShow() {
		this.consumeMiniProgramPayReturn()
		this.loadData()
	},
	onUnload() {
		this.finishPayFlow()
		if (this.miniProgramPayReturnHandler) {
			uni.$off('MINI_PROGRAM_PAY_RETURN', this.miniProgramPayReturnHandler)
			this.miniProgramPayReturnHandler = null
		}
	},
	methods: {
		safeHideLoading() {
			try { uni.hideLoading() } catch (e) { /* ignore */ }
		},
		/**
		 * 复位“支付中/确认中”状态并清掉所有定时器。
		 * 所有退出路径（成功/失败/取消/超时/页面卸载）都必须走这里，
		 * 保证按钮永远不会永久停在“支付中...”。
		 */
		finishPayFlow() {
			this.stopPolling()
			this.clearPayCallbackTimer()
			this.safeHideLoading()
			this.purchasing = false
			this.confirming = false
		},
		clearPayCallbackTimer() {
			if (this.payCallbackTimer) {
				clearTimeout(this.payCallbackTimer)
				this.payCallbackTimer = null
			}
		},
		/** 微信开发者工具调试环境（虚拟支付的沙箱支付调试就在这个环境里）。 */
		isDevtoolsEnv() {
			try {
				const info = uni.getSystemInfoSync()
				return !!(info && (info.platform === 'devtools' || String(info.system || '').toLowerCase().indexOf('devtools') >= 0))
			} catch (e) {
				return false
			}
		},
		formatPrice(yuan) {
			if (yuan == null && yuan !== 0) return ''
			const num = Number(yuan)
			return Number.isInteger(num) ? String(num) : num.toFixed(2)
		},
		levelText(level) {
			return { 1: '普通', 2: '优先', 3: '极速' }[level] || '优先'
		},
		consumeMiniProgramPayReturn() {
			const payload = uni.getStorageSync('__mini_program_pay_return__')
			if (payload) this.handleMiniProgramPayReturn(payload)
		},
		async handleMiniProgramPayReturn(payload = {}) {
			if (!payload) return false
			const signature = [payload.payResult || '', payload.bizType || '', payload.orderNo || '', payload.bridgeNo || ''].join('|')
			if (payload.payResult === 'cancel') {
				if (signature && signature === this.lastHandledMiniProgramPaySignature) return false
				this.lastHandledMiniProgramPaySignature = signature
				uni.removeStorageSync('__mini_program_pay_return__')
				this.finishPayFlow()
				uni.showToast({ title: '您已取消支付', icon: 'none' })
				return true
			}
			if (!payload || payload.payResult !== 'success' || payload.bizType !== 'virtual_sync_boost') return false
			if (signature && signature === this.lastHandledMiniProgramPaySignature) return false
			this.lastHandledMiniProgramPaySignature = signature
			uni.removeStorageSync('__mini_program_pay_return__')
			this.finishPayFlow()
			try { await this.loadData() } catch (e) { /* ignore */ }
			setTimeout(() => {
				uni.showModal({
					title: this.paySuccessContent.includes('续费成功') ? '续费成功' : '购买成功',
					content: this.paySuccessContent,
					showCancel: false
				})
			}, 80)
			return true
		},
		async launchBridgePay() {
			const pkg = this.selectedPackage
			if (!pkg) throw new Error('未选择加速套餐')
			const launchQuery = [
				`bizType=${encodeURIComponent('virtual_sync_boost')}`,
				`orderType=${encodeURIComponent('10')}`,
				`packageId=${encodeURIComponent(String(pkg.id || ''))}`,
				`quantity=${encodeURIComponent('1')}`,
				`payAmount=${encodeURIComponent(String(pkg.priceYuan || ''))}`,
				`productName=${encodeURIComponent(String(pkg.name || '同步加速套餐'))}`
			]
			const merchantName = env.wechatMiniProgram && env.wechatMiniProgram.paymentMerchantName ? String(env.wechatMiniProgram.paymentMerchantName) : ''
			if (merchantName) launchQuery.push(`merchantName=${encodeURIComponent(merchantName)}`)
			const launchPath = `subpages/payment/bridge?${launchQuery.join('&')}`
			uni.showLoading({ title: '正在打开微信...' })
			await launchAppMiniProgramPage(launchPath)
			this.safeHideLoading()
			uni.showToast({ title: '已打开微信小程序支付页', icon: 'none', duration: 2500 })
		},
		async loadData() {
			this.loading = true
			try {
				const [myRes, pkgRes] = await Promise.all([getMySyncBoost(), getSyncBoostPackages()])
				if (myRes && myRes.code === 200 && myRes.data) {
					const d = myRes.data
					this.myBoost = {
						levelText: this.levelText(d.level),
						expireTime: d.expireTime ? String(d.expireTime).replace('T', ' ').slice(0, 10) : '',
						remainingDays: d.remainingDays,
						// level 必须保留：续费等级提示（升级/降级）要用当前等级和所选套餐等级比对。
						// 之前只取了 levelText 字符串，无法比较大小，所以等级变化只能瞎猜。
						level: d.level,
						// 原始到期时间（含时分秒）：算续费顺延日期时要用本地 00:00 归一化，
						// 上面 expireTime 已被 slice 成 YYYY-MM-DD，正好也能解析，这里显式保留原值更稳。
						rawExpireTime: d.expireTime
					}
				} else {
					this.myBoost = null
				}
				if (pkgRes && pkgRes.code === 200) {
					this.packages = (pkgRes.data || []).map(p => ({
						id: p.id,
						name: p.name,
						priceYuan: p.priceYuan != null ? p.priceYuan : ((Number(p.priceCent) || 0) / 100),
						days: p.days,
						level: p.level,
						levelText: this.levelText(p.level),
						remark: p.remark
					}))
				} else {
					this.packages = []
				}
			} catch (e) {
				console.error('加载加速套餐失败:', e)
			} finally {
				this.loading = false
			}
		},
		async handlePurchase() {
			if (this.purchasing || this.confirming || !this.selectedPackage) return
			console.log('[购买加速套餐] 选中套餐:', this.selectedPackage)
			this.purchasing = true
			uni.showLoading({ title: '创建订单中...' })
			try {
				// #ifdef APP-PLUS
				await this.launchBridgePay()
				return
				// #endif

				// 1. 获取微信登录 code
				let wxCode = ''
				// #ifdef MP-WEIXIN
				try {
					const loginRes = await new Promise((resolve, reject) => {
						uni.login({ provider: 'weixin', success: resolve, fail: reject })
					})
					wxCode = loginRes.code || ''
				} catch (e) {
					console.warn('获取 wx.login code 失败:', e)
				}
				// #endif

				// 2. 通用虚拟支付下单（orderType=10 同步加速）
				const res = await this.$post('/virtualPayment/purchase', {
					orderType: 10,
					wxCode,
					packageId: this.selectedPackage.id,
					quantity: 1
				})
				this.safeHideLoading()
				if (res && res.code === 200 && res.data) {
					await this.callWechatPay(res.data)
				} else {
					uni.showToast({ title: res.message || '创建订单失败', icon: 'none' })
				}
			} catch (e) {
				this.safeHideLoading()
				console.error('购买失败:', e)
				uni.showToast({ title: '创建订单失败', icon: 'none' })
			} finally {
				// 只复位“下单”阶段；真正的支付中/确认中状态由 callWechatPay + 轮询托管，
				// 且它们都保证有上限（PAY_RESULT_TIMEOUT_MS / POLL_TIMEOUT_MS），不会永久卡住。
				this.purchasing = false
			}
		},
		async callWechatPay(paymentData) {
			if (!paymentData) { this.finishPayFlow(); return }
			// #ifdef MP-WEIXIN
			if (!paymentData.signature || !paymentData.paySign || !paymentData.signData) {
				uni.showToast({ title: '支付参数不完整，请重试', icon: 'none' })
				this.finishPayFlow()
				return
			}
			let callbackTimedOut = false
			try {
				await new Promise((resolve, reject) => {
					let settled = false
					// 关键兜底：微信开发者工具「沙箱支付调试」等场景下 success/fail 都可能不回调，
					// 到点必须自己往下走（去查单），绝不能无限 await 导致按钮永久停在“支付中...”。
					this.clearPayCallbackTimer()
					this.payCallbackTimer = setTimeout(() => {
						if (settled) return
						settled = true
						this.payCallbackTimer = null
						callbackTimedOut = true
						resolve()
					}, PAY_RESULT_TIMEOUT_MS)
					const settle = (fn) => (arg) => {
						if (settled) return
						settled = true
						this.clearPayCallbackTimer()
						fn(arg)
					}
					uni.requestVirtualPayment({
						signData: paymentData.signData,
						mode: 'short_series_goods',
						paySig: paymentData.paySign,
						signature: paymentData.signature,
						success: settle(resolve),
						fail: settle(reject),
						complete: () => { /* 结论只认 success / fail / 超时 三者之一 */ }
					})
				})
			} catch (error) {
				// 微信明确返回“失败/取消”：复位状态并提示，不再轮询
				console.error('[同步加速] 微信虚拟支付失败或取消:', error)
				const errMsg = (error && error.errMsg) || ''
				const cancelled = errMsg.indexOf('cancel') >= 0 || errMsg.indexOf('取消') >= 0
				this.finishPayFlow()
				setTimeout(() => {
					uni.showToast({
						title: cancelled ? '已取消支付' : ('支付失败' + (errMsg ? '：' + errMsg : '')),
						icon: 'none',
						duration: 2500
					})
				}, 100)
				return
			}
			// success 或“回调超时未返回”都走查单：以服务端结果为准（后端会去微信主动查单）
			this.confirming = true
			uni.showLoading({ title: callbackTimedOut ? '确认支付结果...' : '处理中...' })
			this.startPolling(paymentData)
			// #endif
			// #ifndef MP-WEIXIN
			try {
				const packageValue = paymentData.packageStr || paymentData['package'] || paymentData.packageValue
				if (!packageValue || !paymentData.paySign) {
					uni.showToast({ title: '支付参数不完整', icon: 'none' })
					return
				}
				await new Promise((resolve, reject) => {
					uni.requestPayment({
						provider: 'wxpay',
						timeStamp: paymentData.timeStamp || paymentData.timestamp,
						nonceStr: paymentData.nonceStr,
						package: packageValue,
						signType: paymentData.signType || 'MD5',
						paySign: paymentData.paySign,
						success: resolve,
						fail: reject
					})
				})
				uni.showModal({
					title: this.paySuccessContent.includes('续费成功') ? '续费成功' : '购买成功',
					content: this.paySuccessContent,
					showCancel: false,
					success: () => { this.loadData() }
				})
			} catch (error) {
				if (error.errMsg && error.errMsg.includes('cancel')) {
					uni.showToast({ title: '已取消支付', icon: 'none' })
				} else {
					uni.showToast({ title: '支付失败: ' + (error.errMsg || '未知错误'), icon: 'none' })
				}
			}
			// #endif
		},
		startPolling(orderInfo) {
			const orderNo = orderInfo && orderInfo.orderNo ? String(orderInfo.orderNo) : ''
			const openId = orderInfo && orderInfo.openId ? String(orderInfo.openId) : ''
			this.stopPolling()
			if (!orderNo) {
				this.finishPayFlow()
				uni.showToast({ title: '订单号缺失，请到“我的-同步加速”查看结果', icon: 'none', duration: 3000 })
				return
			}
			const startedAt = Date.now()
			let pollTimes = 0
			let busy = false
			this.pollTimer = setInterval(async () => {
				// 总时长封顶：到点必须复位状态并给明确提示，绝不无限轮询
				if (Date.now() - startedAt > POLL_TIMEOUT_MS) {
					this.finishPayFlow()
					this.showPayResultUnknownTip()
					return
				}
				if (busy) return
				busy = true
				pollTimes++
				// 每 ACTIVE_QUERY_EVERY 次带一次主动查单：本地未支付时由后端去微信确认（避免打爆微信接口）
				const activeQuery = (pollTimes % ACTIVE_QUERY_EVERY === 0) ? '&activeQuery=1' : ''
				try {
					const url = `/virtualPayment/paymentOrder/queryStatus?orderNo=${encodeURIComponent(orderNo)}`
						+ (openId ? `&openId=${encodeURIComponent(openId)}` : '')
						+ activeQuery
					const res = await this.$get(url, {}, { showLoading: false, showError: false, skipAuthRedirect: true })
					if (res && res.code === 200) {
						const status = Number(res.data)
						if (status === 3) {
							this.onPaySuccess()
						} else if (status === 4) {
							this.onPayFailed('支付失败，请重试或联系客服')
						} else if (status === 5) {
							this.onPayFailed('订单已关闭，请重新发起支付')
						}
					}
				} catch (e) {
					console.error('[同步加速] 查询支付状态失败:', e)
				} finally {
					busy = false
				}
			}, POLL_INTERVAL_MS)
		},
		onPaySuccess() {
			this.finishPayFlow()
			uni.showModal({
				title: this.paySuccessContent.includes('续费成功') ? '续费成功' : '购买成功',
				content: this.paySuccessContent,
				showCancel: false,
				success: () => { this.loadData() }
			})
			this.loadData()
		},
		onPayFailed(message) {
			this.finishPayFlow()
			uni.showToast({ title: message, icon: 'none', duration: 3000 })
		},
		/**
		 * 轮询到上限仍未确认时的可操作提示（替代原来的静默卡住）。
		 * 如果是微信开发者工具，额外说明沙箱支付调试不会回调小程序，需真机验证。
		 */
		showPayResultUnknownTip() {
			const devtoolsTip = this.isDevtoolsEnv()
				? '\n\n当前是微信开发者工具调试环境：用“沙箱支付调试”扫码支付时，微信不会把支付结果回调给小程序，所以这里查不到结果。请用真机（体验版/正式版）验证完整流程。'
				: ''
			uni.showModal({
				title: '支付结果待确认',
				content: '暂未查到支付结果。若您已完成付款，权益通常几分钟内到账，可点“刷新”查看；若已扣款仍未生效，请联系客服。' + devtoolsTip,
				confirmText: '刷新',
				cancelText: '知道了',
				success: (r) => { if (r.confirm) this.loadData() }
			})
		},
		stopPolling() {
			if (this.pollTimer) {
				clearInterval(this.pollTimer)
				this.pollTimer = null
			}
		}
	}
}
</script>

<style lang="scss" scoped>
.boost-container {
	min-height: 100vh;
	background: #f7f7f7;
	padding-bottom: 140rpx;
}

.boost-overview {
	margin: 20rpx;
	padding: 30rpx;
	background: linear-gradient(135deg, #FFB347 0%, #FF9500 100%);
	border-radius: 20rpx;
	color: #fff;

	.overview-label {
		font-size: 24rpx;
		opacity: 0.9;
	}

	.overview-value {
		margin-top: 12rpx;

		.boost-name {
			font-size: 42rpx;
			font-weight: bold;
		}

		.boost-expire {
			display: block;
			margin-top: 8rpx;
			font-size: 24rpx;
			opacity: 0.9;
		}
	}

	.boost-free-tip {
		margin-top: 16rpx;
		display: inline-block;
		background: rgba(255, 255, 255, 0.25);
		border-radius: 8rpx;
		padding: 4rpx 16rpx;
		font-size: 24rpx;
	}
}

.section-header {
	padding: 30rpx 30rpx 16rpx;

	.section-title {
		font-size: 32rpx;
		font-weight: bold;
		color: #333;
	}
}

.package-list {
	display: flex;
	flex-wrap: wrap;
	padding: 0 20rpx;
	box-sizing: border-box;

	.package-card {
		width: calc(50% - 16rpx);
		margin: 8rpx;
		padding: 24rpx 20rpx;
		box-sizing: border-box;
		background: #fff;
		border-radius: 16rpx;
		border: 3rpx solid transparent;
		position: relative;
		transition: all 0.2s;

		&.selected {
			border-color: #FF9500;
			background: #fff8f0;
		}

		.selected-icon {
			position: absolute;
			top: 12rpx;
			right: 12rpx;
		}

		.card-top {
			display: flex;
			align-items: center;
			justify-content: space-between;

			.package-name {
				font-size: 30rpx;
				font-weight: bold;
				color: #333;
			}

			.package-level-tag {
				background: rgba(255, 149, 0, 0.12);
				border-radius: 6rpx;
				padding: 4rpx 12rpx;

				text {
					font-size: 22rpx;
					color: #FF9500;
					font-weight: 500;
				}
			}
		}

		.card-bottom {
			margin-top: 16rpx;
			display: flex;
			align-items: baseline;
			justify-content: space-between;

			.package-price {
				color: #ff6b6b;

				.price-symbol {
					font-size: 24rpx;
				}

				.price-num {
					font-size: 36rpx;
					font-weight: bold;
				}
			}

			.package-days {
				font-size: 24rpx;
				color: #999;

				text {}
			}
		}

		.package-desc {
			margin-top: 12rpx;
			font-size: 22rpx;
			color: #999;
			overflow: hidden;
			text-overflow: ellipsis;
			white-space: nowrap;
		}
	}
}

/* ===== 为什么要购买加速套餐（2026-11-02 替换原「加速效果说明」+「购买说明」）=====
   视觉对齐甲方截图：
   · 白卡 + 16rpx 圆角，与页面其它卡片同一套语言；
   · 标题 32rpx 加粗 + 🔍，正文 26rpx 深灰（截图正文是深色，不用 22rpx 灰字，
     否则会像免责条款一样被弱化）；
   · 三条 ✅ 收益点用 flex 左图标右文字，文字可换行（min-width: 0 防溢出）；
   · 底部说明用左侧 6rpx 灰竖线做引用块，与截图一致。
   margin 底部留 30rpx，配合页面根容器 padding-bottom（140rpx）不被悬浮购买栏压住。 */
.why-section {
	margin: 30rpx 20rpx;
	padding: 28rpx 24rpx;
	background: #fff;
	border-radius: 16rpx;
	display: flex;
	flex-direction: column;

	.why-header {
		display: flex;
		align-items: center;
		margin-bottom: 20rpx;
	}

	/* emoji 图标比文字略大一点，和截图的放大镜比例接近 */
	.why-icon {
		margin-right: 10rpx;
		font-size: 32rpx;
		line-height: 1.2;
	}

	.why-title {
		font-size: 32rpx;
		font-weight: bold;
		color: #1a1a1a;
		line-height: 1.4;
	}

	.why-paragraph {
		font-size: 26rpx;
		color: #333;
		line-height: 1.8;
		/* 长句按容器宽度自动换行（微信 text 组件默认换行，这里显式声明避免
		   在 flex 列布局里被当成单行撑宽） */
		word-break: break-all;
	}

	.why-points {
		/* 与上面两段说明拉开一点距离，呼应截图里"背景说明 → 收益点"的段落层次 */
		margin-top: 18rpx;
	}

	.why-point {
		display: flex;
		align-items: flex-start;
		margin-bottom: 12rpx;

		.why-check {
			margin-right: 10rpx;
			font-size: 26rpx;
			line-height: 1.8;
			/* 不参与压缩，保证 ✅ 始终完整显示 */
			flex-shrink: 0;
		}

		.why-point-text {
			/* flex: 1 + min-width: 0：让长文案在剩余宽度内换行，而不是把图标挤变形 */
			flex: 1;
			min-width: 0;
			font-size: 26rpx;
			color: #333;
			line-height: 1.8;
			word-break: break-all;
		}
	}

	.why-note {
		margin-top: 18rpx;
		padding-left: 16rpx;
		/* 截图里的引用竖线：灰色细线贴在文字左侧，只用 border 实现，不加图片 */
		border-left: 6rpx solid #d9d9d9;

		.why-note-text {
			font-size: 24rpx;
			color: #999;
			line-height: 1.8;
			word-break: break-all;
		}
	}
}

.empty-state {
	width: 100%;
	text-align: center;
	padding: 80rpx 0;

	.empty-text {
		font-size: 28rpx;
		color: #999;
	}
}

.bottom-action {
	position: fixed;
	bottom: 0;
	left: 0;
	right: 0;
	padding: 20rpx 30rpx;
	padding-bottom: calc(20rpx + env(safe-area-inset-bottom));
	background: #fff;
	box-shadow: 0 -2rpx 10rpx rgba(0, 0, 0, 0.05);

	/*
		续费预演行（需求：新增套餐续费业务逻辑）
		放在购买按钮上方，让用户在付款前就知道"续多少天、到期变成哪天、等级会不会变"。
		文字用主色（橙）而非灰色：这是用户决策的关键信息，不该被弱化。
	*/
	.renew-preview {
		display: flex;
		flex-direction: column;
		padding: 0 6rpx 14rpx;

		.renew-preview-main {
			font-size: 24rpx;
			color: #FF9500;
			font-weight: 500;
			line-height: 1.5;
		}

		/* 等级提示是次要信息（只影响极少数升级/降级场景），缩小并降级为同色浅阶 */
		.renew-preview-tip {
			margin-top: 2rpx;
			font-size: 22rpx;
			color: #FFB347;
		}
	}

	.buy-btn {
		height: 88rpx;
		background: linear-gradient(135deg, #FFB347 0%, #FF9500 100%);
		border-radius: 44rpx;
		display: flex;
		align-items: center;
		justify-content: center;

		text {
			font-size: 32rpx;
			color: #fff;
			font-weight: 500;
		}

		&.disabled {
			opacity: 0.6;
		}
	}
}
</style>
