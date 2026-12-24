<template>
	<view class="card-container">
		<!-- 顶部Tab -->
		<view class="tab-bar">
			<view :class="['tab-item', activeTab === 'cards' ? 'active' : '']" @click="activeTab = 'cards'">我的卡密</view>
			<view v-if="hasSubordinates" :class="['tab-item', activeTab === 'subordinates' ? 'active' : '']"
				@click="switchToSubordinates">下级代理商</view>
		</view>

		<!-- Tab1: 卡密列表 -->
		<view v-if="activeTab === 'cards'">
			<!-- 卡密统计 -->
			<view class="card-stats-header">
				<view class="stat-item">
					<text class="stat-label">总的卡密</text>
					<text class="stat-value">{{ dis.z_nums }}</text>
				</view>
				<view class="stat-item">
					<text class="stat-label">已激活</text>
					<text class="stat-value">{{ dis.activate_nums }}</text>
				</view>
				<view class="stat-item">
					<text class="stat-label">未激活</text>
					<text class="stat-value">{{ dis.inactiveNums }}</text>
				</view>
			</view>

			<!-- 操作栏 -->
			<view class="action-bar">
				<view class="select-all">
					<checkbox-group @change="selectAllChange">
						<label>
							<checkbox :checked="selectAll" color="#45A3FD" />全选
						</label>
					</checkbox-group>
				</view>
				<button class="copy-btn" :disabled="selectedCards.length === 0" @click="batchCopy">
					批量复制
				</button>
				<view class="filter-container">
					<view class="filter-btn" @click="toggleCardTypeFilter">
						<text>{{cardTypeOptions.find(item => item.value === cardTypeFilter).label}}</text>
						<text class="arrow" :class="{ open: showCardTypeFilter }">▼</text>
					</view>
					<view v-if="showCardTypeFilter" class="filter-dropdown">
						<view v-for="(option, ctIdx) in cardTypeOptions" :key="ctIdx" class="filter-option"
							:class="{ active: cardTypeFilter === option.value }"
							@click="selectCardTypeFilter(option.value)">
							{{ option.label }}
						</view>
					</view>
				</view>
				<view class="filter-container">
					<view class="filter-btn" @click="toggleFilter">
						<text>{{filterOptions.find(item => item.value === filterStatus).label}}</text>
						<text class="arrow" :class="{ open: showFilter }">▼</text>
					</view>
					<view v-if="showFilter" class="filter-dropdown">
						<view v-for="option in filterOptions" :key="option.value" class="filter-option"
							:class="{ active: filterStatus === option.value }" @click="selectFilter(option.value)">
							{{ option.label }}
						</view>
					</view>
				</view>
			</view>

			<!-- 卡密列表 -->
			<scroll-view scroll-y class="card-list" @scrolltolower="loadMoreCards"
				:refresher-enabled="_refresherEnabled"
				<!-- #ifdef APP-PLUS -->
				:refresher-default-style="_appRefreshStyle"
				<!-- #endif -->
				:refresher-triggered="refreshTriggered"
				@refresherrefresh="onScrollViewRefresh">
			<!-- #ifdef APP-PLUS -->
			<view v-if="refreshTriggered" class="app-refresh-indicator">
				<view class="app-refresh-dot"></view>
				<view class="app-refresh-dot"></view>
				<view class="app-refresh-dot"></view>
			</view>
			<!-- #endif -->
				<view v-for="(item, index) in cardList" :key="index" class="card-item">
					<view class="card-main">
						<view class="card-left">
							<checkbox-group @change="(e) => selectChange(e, index)">
								<checkbox :checked="selectedCards.includes(index)" color="#45A3FD" />
							</checkbox-group>
							<view class="card-info">
								<text class="card-no">{{ item.cardAccount }}</text>
								<text class="card-type-tag" :class="{ agent: item.cardType === 2 }">
									{{ item.cardType === 2 ? '代理商卡密' : '会员卡密' }}
								</text>
								<text class="card-pwd">套餐: {{ item.packageName }}</text>
							</view>
						</view>
						<view class="card-right">
							<text class="card-status" :class="{ active: item.is_activated === 1 }">
								{{ item.is_activated === 1 ? '已激活' : '未激活' }}
							</text>
							<button class="copy-btn" @click="copyCard(item)">复制</button>
						</view>
					</view>
					<!-- 已激活：底部显示激活人信息 -->
					<view v-if="item.is_activated === 1 && item.activatedUserId" class="activated-user-row">
						<view class="activated-label">激活人</view>
						<view class="activated-detail">
							<image v-if="item.activatedAvatar" :src="item.activatedAvatar" class="activated-avatar"
								mode="aspectFill" />
							<view v-else class="activated-avatar-placeholder">
								<text class="placeholder-text">{{ getAvatarText(item.activatedNickname || '?') }}</text>
							</view>
							<view class="activated-text">
								<text class="activated-name">{{ item.activatedNickname || '未知用户' }}</text>
								<text class="activated-id">ID: {{ item.activatedUserId }}</text>
							</view>
						</view>
					</view>
				</view>

				<!-- 空状态 -->
				<view v-if="cardList.length === 0" class="empty-state">
					<image src="/static/images/empty-card-blue.png" class="empty-img"></image>
					<text class="empty-text">暂无卡密数据</text>
					<button class="buy-btn" @click="goToBuy">去购买</button>
				</view>

				<!-- 底部加载状态 -->
				<view class="load-more" v-if="cardList.length > 0">
					<text v-if="loading">加载中...</text>
					<text v-else-if="!hasMore">没有更多了</text>
				</view>
			</scroll-view>

			<!-- 底部购买按钮 -->
			<view class="footer-bar">
				<button class="buy-btn" @click="goToBuy">批发卡密</button>
			</view>
		</view>

		<!-- Tab2: 下级代理商列表 -->
		<scroll-view v-if="activeTab === 'subordinates'" scroll-y class="subordinate-scroll"
			@scrolltolower="loadMoreSubordinates">
			<view class="subordinate-list">
				<view v-for="item in subordinateList" :key="item.userId" class="subordinate-item">
					<view class="sub-avatar">
						<image v-if="item.avatar" :src="item.avatar" class="avatar-img" mode="aspectFill" />
						<view v-else class="avatar-placeholder"></view>
					</view>
					<view class="sub-info">
						<text class="sub-name">{{ item.nickname || '未设置昵称' }}</text>
						<text class="sub-level">{{ item.agentLevel == 1 ? '一级代理' : '二级代理' }}</text>
						<text class="sub-package" v-if="item.packageName">{{ item.packageName }}</text>
					</view>
					<view class="sub-actions">
						<button class="transfer-btn" @click="openTransferDialog(item)" size="mini">赠送卡密</button>
					</view>
				</view>

				<!-- 底部状态 -->
				<view class="load-more">
					<text v-if="subLoading">加载中...</text>
					<text v-else-if="subNoMore && subordinateList.length > 0">没有更多了</text>
					<text v-else-if="!subLoading && subordinateList.length === 0">暂无下级用户</text>
				</view>
			</view>
		</scroll-view>

		<!-- 赠送卡密弹窗（购买赠送模式） -->
		<uni-popup ref="transferPopup" type="bottom" :mask-click="false">
			<view class="transfer-popup" v-if="showTransferPopup">
				<view class="popup-header">
					<text class="popup-title">赠送卡密给 {{ transferTarget.nickname }}</text>
					<text class="popup-close" @click="closeTransferPopup">✕</text>
				</view>

				<!-- 选择卡密类型 -->
				<view class="card-type-select">
					<text class="select-label">卡密类型</text>
					<view class="type-options">
						<view :class="['type-option', giftCardType === 1 ? 'active' : '']"
							@click="switchGiftCardType(1)">
							<text>会员卡密</text>
						</view>
						<view v-if="isFirstLevelAgent" :class="['type-option', giftCardType === 2 ? 'active' : '']"
							@click="switchGiftCardType(2)">
							<text>代理商卡密</text>
						</view>
					</view>
				</view>

				<!-- 选择套餐 -->
				<view class="package-select">
					<text class="select-label">选择套餐</text>
					<scroll-view scroll-y class="package-list">
						<view v-for="(pkg, pi) in giftPackageList" :key="pi"
							:class="['package-option', giftSelectedPackage && giftSelectedPackage.id === pkg.id ? 'active' : '']"
							@click="giftSelectedPackage = pkg">
							<view class="package-info">
								<text class="package-name">{{ pkg.packageName }}</text>
								<view class="package-price-row">
									<text class="package-price">¥{{ getDisplayPrice(getGiftBasePrice(pkg)) }}</text>
									<text class="package-original-price" v-if="hasDiscount">¥{{
										formatPrice(getGiftBasePrice(pkg)) }}</text>
								</view>
							</view>
							<view class="package-radio">
								<view
									:class="['radio-dot', giftSelectedPackage && giftSelectedPackage.id === pkg.id ? 'checked' : '']">
								</view>
							</view>
						</view>
						<view v-if="giftPackageList.length === 0" class="empty-text"
							style="text-align: center; padding: 40rpx;">
							暂无可选套餐
						</view>
					</scroll-view>
				</view>

				<!-- 购买数量 -->
				<view class="quantity-select">
					<text class="select-label">购买数量</text>
					<view class="quantity-control">
						<view class="qty-btn" @click="giftQuantity > 1 ? giftQuantity-- : null">-</view>
						<text class="qty-value">{{ giftQuantity }}</text>
						<view class="qty-btn" @click="giftQuantity < 100 ? giftQuantity++ : null">+</view>
					</view>
				</view>

				<!-- 选择支付方式 -->
				<view class="payment-select">
					<text class="select-label">支付方式</text>
					<view class="payment-options">
						<view :class="['pay-option', giftPaymentMethod === 2 ? 'active' : '']"
							@click="giftPaymentMethod = 2">
							<text>佣金支付（余额: ¥{{ commissionBalance }}）</text>
						</view>
						<view :class="['pay-option', giftPaymentMethod === 1 ? 'active' : '']"
							@click="giftPaymentMethod = 1">
							<text>微信支付</text>
						</view>
					</view>
				</view>

				<!-- 费用明细 -->
				<view class="cost-summary" v-if="giftSelectedPackage">
					<text>共 {{ giftQuantity }} 张 单价 ¥{{ giftUnitPrice }}</text>
					<text class="cost-amount">合计: ¥{{ giftTotalPrice }}</text>
				</view>

				<button class="confirm-transfer-btn" @click="confirmGiftPurchase" :loading="transferLoading"
					:disabled="!giftSelectedPackage">
					确认购买赠送（{{ giftQuantity }}张）
				</button>
			</view>
		</uni-popup>
	</view>
</template>

<script>
import env from '@/config/env.js'
import { launchAppMiniProgramPage } from '@/utils/paymentBridge.js'

export default {
	data() {
		return {
			activeTab: 'cards',
			dis: {
				activate_nums: 0,
				inactiveNums: 0,
				z_nums: 0
			},
			selectAll: false,
			selectedCards: [],
			cardList: [],
			page: 1,
			pageSize: 20,
			hasMore: false,
			loading: false,
			filterStatus: 0,
			filterOptions: [
				{ label: '全部', value: -1 },
				{ label: '已激活', value: 1 },
				{ label: '未激活', value: 0 }
			],
			showFilter: false,
			cardTypeFilter: null,
			cardTypeOptions: [
				{ label: '全部类型', value: null },
				{ label: '会员', value: 1 },
				{ label: '代理商', value: 2 }
			],
			showCardTypeFilter: false,
			// 下级代理商相关
			hasSubordinates: false,
			subordinateList: [],
			subPage: 1,
			subPageSize: 20,
			subLoading: false,
			subNoMore: false,
			// 赠送购买相关
			showTransferPopup: false,
			transferTarget: {},
			giftCardType: 1,               // 1=会员卡密, 2=代理商卡密
			giftPackageList: [],            // 套餐列表
			giftSelectedPackage: null,      // 选中的套餐
			giftQuantity: 1,                // 购买数量
			giftPaymentMethod: 2,           // 2=佣金支付, 1=微信支付
			transferLoading: false,
			commissionBalance: 0,
			discountRate: 1,
			agentPackageListAll: [],
			miniProgramPayReturnHandler: null,
			lastHandledMiniProgramPaySignature: ''
		}
	},
	computed: {
		hasDiscount() {
			const rate = Number(this.discountRate)
			return rate > 0 && rate < 1
		},
		isFirstLevelAgent() {
			const best = this.getCurrentAgentBest(this.agentPackageListAll)
			return best !== null && best.level === 1
		},
		giftUnitPrice() {
			if (!this.giftSelectedPackage) return '0.00'
			const price = this.getGiftBasePrice(this.giftSelectedPackage)
			return this.getDisplayPrice(price)
		},
		giftTotalPrice() {
			if (!this.giftSelectedPackage) return '0.00'
			const unitPrice = Number(this.giftUnitPrice)
			return (unitPrice * this.giftQuantity).toFixed(2)
		}
	},
	onLoad(options) {
		this.miniProgramPayReturnHandler = (payload = {}) => {
			this.handleMiniProgramPayReturn(payload)
		}
		uni.$on('MINI_PROGRAM_PAY_RETURN', this.miniProgramPayReturnHandler)
		this.getagentdis()
		this.loadCards()
		this.checkSubordinates()
		this.loadAgentPackageListForLevel()
	},
	onShow() {
		this.consumeMiniProgramPayReturn()
	},
	onUnload() {
		if (this.miniProgramPayReturnHandler) {
			uni.$off('MINI_PROGRAM_PAY_RETURN', this.miniProgramPayReturnHandler)
			this.miniProgramPayReturnHandler = null
		}
	},
	onPullDownRefresh() {
		this.page = 1
		this.cardList = []
		this.loadCards().then(() => {
			uni.stopPullDownRefresh()
		})
	},
	methods: {
		getTransferTargetUserId() {
			return this.transferTarget.userId || this.transferTarget.id || this.transferTarget.refUserId || ''
		},
		getGiftPackageId() {
			return (this.giftSelectedPackage && (this.giftSelectedPackage.id || this.giftSelectedPackage.packageId)) || ''
		},
		getGiftPackageName() {
			return (this.giftSelectedPackage && (this.giftSelectedPackage.packageName || this.giftSelectedPackage.name)) || '赠送卡密订单'
		},
		safeHideLoading() {
			try {
				uni.hideLoading()
			} catch (e) {
				// ignore
			}
		},
		consumeMiniProgramPayReturn() {
			const payload = uni.getStorageSync('__mini_program_pay_return__')
			if (payload) {
				this.handleMiniProgramPayReturn(payload)
			}
		},
		async handleMiniProgramPayReturn(payload = {}) {
			if (!payload) {
				return false
			}
			if (payload.payResult === 'cancel') {
				const signature = [
					payload.payResult || '',
					payload.bizType || '',
					payload.orderNo || '',
					payload.bridgeNo || ''
				].join('|')
				if (signature && signature === this.lastHandledMiniProgramPaySignature) {
					return false
				}
				this.lastHandledMiniProgramPaySignature = signature
				uni.removeStorageSync('__mini_program_pay_return__')
				this.safeHideLoading()
				this.transferLoading = false
				this.closeTransferPopup()
				uni.showToast({
					title: '你已取消支付',
					icon: 'none'
				})
				return true
			}
			if (!payload || payload.payResult !== 'success' || payload.bizType !== 'virtual_agent_gift_purchase') {
				return false
			}

			const signature = [
				payload.payResult || '',
				payload.bizType || '',
				payload.orderNo || '',
				payload.bridgeNo || ''
			].join('|')
			if (signature && signature === this.lastHandledMiniProgramPaySignature) {
				return false
			}
			this.lastHandledMiniProgramPaySignature = signature

			uni.removeStorageSync('__mini_program_pay_return__')
			this.safeHideLoading()
			this.transferLoading = false
			this.closeTransferPopup()
			this.page = 1
			this.cardList = []

			try {
				await Promise.all([
					this.getagentdis(),
					this.loadCards()
				])
			} catch (e) {}

			setTimeout(() => {
				uni.showModal({
					title: '支付成功',
					content: '赠送卡密支付成功',
					showCancel: false
				})
			}, 80)
			return true
		},
		async launchGiftBridgePay() {
			const unitPrice = Number(this.giftUnitPrice || 0)
			const totalPrice = (unitPrice * Number(this.giftQuantity || 1)).toFixed(2)
			const targetUserId = this.getTransferTargetUserId()
			const packageId = this.getGiftPackageId()
			if (!targetUserId || !packageId) {
				throw new Error('赠送对象或套餐信息缺失')
			}
			const launchQuery = [
				`bizType=${encodeURIComponent('virtual_agent_gift_purchase')}`,
				`orderType=${encodeURIComponent('6')}`,
				`packageId=${encodeURIComponent(String(packageId))}`,
				`quantity=${encodeURIComponent(String(this.giftQuantity || 1))}`,
				`cardType=${encodeURIComponent(String(this.giftCardType || 1))}`,
				`targetUserId=${encodeURIComponent(String(targetUserId))}`,
				`payAmount=${encodeURIComponent(totalPrice)}`,
				`productName=${encodeURIComponent(String(this.getGiftPackageName()))}`
			]
			const merchantName = env.wechatMiniProgram && env.wechatMiniProgram.paymentMerchantName
				? String(env.wechatMiniProgram.paymentMerchantName)
				: ''
			if (merchantName) {
				launchQuery.push(`merchantName=${encodeURIComponent(merchantName)}`)
			}
			const launchPath = `subpages/payment/bridge?${launchQuery.join('&')}`

			uni.showLoading({
				title: '正在打开微信...'
			})
			await launchAppMiniProgramPage(launchPath)
			this.safeHideLoading()
			uni.showToast({
				title: '已打开微信小程序支付页',
				icon: 'none',
				duration: 2500
			})
		},
		getAvatarText(name) {
			if (!name) return '商';
			return String(name).substring(0, 1);
		},
		async loadAgentPackageListForLevel() {
			try {
				const res = await this.$get('/membership/agent/agentpackagelist')
				if (res.code === 200 && res.data) {
					this.agentPackageListAll = res.data
				}
			} catch (e) {
				this.agentPackageListAll = []
			}
		},
		loadMoreCards() {
			if (this.hasMore && !this.loading) {
				this.page++
				this.loadCards()
			}
		},
		getGiftBasePrice(pkg) {
			if (!pkg) return 0
			if (this.giftCardType === 2) {
				return Number(pkg.activityPrice) || 0
			}
			const price = Number(pkg.price)
			return price || Number(pkg.packagePrice) || 0
		},
		formatPrice(value) {
			const price = Number(value) || 0
			return price.toFixed(2)
		},
		getDisplayPrice(originalPrice) {
			const price = Number(originalPrice) || 0
			const rate = Number(this.discountRate)
			if (!rate || rate <= 0 || rate >= 1) return price.toFixed(2)
			return (Math.round(price * rate * 100) / 100).toFixed(2)
		},
		getagentdis() {
			return this.$get('/membership/agent/dis').then(res => {
				if (res.code === 200 && res.data) {
					this.dis = res.data
					this.discountRate = res.data.discountRate != null ? res.data.discountRate : 1
				}
			}).catch(() => {
				console.log('获取卡密统计失败')
			})
		},
		toggleFilter() {
			this.showFilter = !this.showFilter
			this.showCardTypeFilter = false
		},
		selectFilter(value) {
			this.filterStatus = value
			this.showFilter = false
			this.page = 1
			this.cardList = []
			this.loadCards()
		},
		toggleCardTypeFilter() {
			this.showCardTypeFilter = !this.showCardTypeFilter
			this.showFilter = false
		},
		selectCardTypeFilter(value) {
			this.cardTypeFilter = value
			this.showCardTypeFilter = false
			this.page = 1
			this.cardList = []
			this.loadCards()
		},
		async loadCards() {
			// 生产级真实API调用
			if (this.loading) return

			this.loading = true

			try {
				uni.showLoading({ title: '加载中...' })

				// 调用真实API获取卡密列表
				const params = {
					page: this.page,
					size: this.pageSize,
				}
				if (this.filterOptions.find(item => item.value === this.filterStatus).label != '全部') {
					params.is_activated = this.filterOptions.find(item => item.value === this.filterStatus).value
				}
				if (this.cardTypeFilter != null) {
					params.cardType = this.cardTypeFilter
				}
				const res = await this.$get('/membership/agent/cards', params)
				if (res.code === 200 && res.data) {
					const data = res.data

					// 格式化卡密数据
					const formattedCards = (data.items || []).map(card => ({
						id: card.id,
						cardAccount: card.cardAccount,
						cardPassword: card.cardPassword,
						packageName: card.packageName || '******',
						is_activated: card.isActivated,
						cardType: card.cardType,
						cardTypeText: card.cardTypeText,
						startTime: card.startTime,
						endTime: card.endTime,
						activatedUserId: card.activatedUserId,
						activatedNickname: card.activatedNickname,
						activatedAvatar: card.activatedAvatar
							|| card.activatedAvatarUrl
							|| card.activated_avatar
							|| card.activatedAvatarName
							|| card.activated_avatar_name
					}))
					console.log(formattedCards, 21321313213);

					if (this.page === 1) {
						this.cardList = formattedCards
					} else {
						this.cardList = [...this.cardList, ...formattedCards]
					}

					// 判断是否还有更多数据
					const total = data.total || 0
					const current = data.page || this.page
					const pageSize = data.size || this.pageSize
					this.hasMore = current < Math.ceil(total / pageSize)

				} else {
					uni.showToast({ title: res.message || '获取卡密列表失败', icon: 'none' })
				}
			} catch (err) {
				console.error('获取卡密列表失败:', err)
				uni.showToast({ title: '网络错误，请稍后重试', icon: 'none' })
			} finally {
				this.loading = false
				uni.hideLoading()
			}
		},
		selectChange(e, index) {
			const checked = e.detail.value.length > 0
			if (checked) {
				if (!this.selectedCards.includes(index)) {
					this.selectedCards.push(index)
				}
			} else {
				this.selectedCards = this.selectedCards.filter(i => i !== index)
			}
			this.selectAll = this.selectedCards.length === this.cardList.length
		},
		selectAllChange(e) {
			this.selectAll = e.detail.value.length > 0
			if (this.selectAll) {
				this.selectedCards = Array.from({
					length: this.cardList.length
				}, (_, i) => i)
			} else {
				this.selectedCards = []
			}
		},
		copyCard(item) {
			const content = item.cardAccount
			this.copyToClipboard(content)
		},
		batchCopy() {
			if (this.selectedCards.length === 0) return

			let content = ''
			this.selectedCards.forEach(index => {
				const item = this.cardList[index]
				content += `${item.cardAccount}\n`
			})

			this.copyToClipboard(content.trim())
		},
		copyToClipboard(content) {
			// #ifdef H5 || APP
			uni.setClipboardData({
				data: content,
				success: () => {
					uni.showToast({
						title: '复制成功',
						icon: 'success'
					})
				}
			})
			// #endif

			// #ifdef MP-WEIXIN
			uni.setClipboardData({
				data: content,
				success: () => {
					uni.hideToast()
					uni.showToast({
						title: '复制成功',
						icon: 'none'
					})
				}
			})
			// #endif
		},
		goToBuy() {
			uni.navigateTo({
				url: '/subpages/kami/BuyAgain'
			})
		},
		// ==================== 下级代理商相关 ====================
		async checkSubordinates() {
			try {
				const res = await this.$get('/agent/subordinates', {
					page: 1,
					pageSize: 1
				})
				if (res.code === 200 && res.data) {
					const items = res.data.items || []
					this.hasSubordinates = items.length > 0
				}
			} catch (err) {
				this.hasSubordinates = false
			}
		},
		async switchToSubordinates() {
			this.activeTab = 'subordinates'
			if (this.subordinateList.length === 0) {
				await this.loadSubordinates()
			}
		},
		async loadSubordinates() {
			if (this.subLoading) return
			this.subLoading = true
			try {
				const res = await this.$get('/agent/subordinates', {
					page: this.subPage,
					pageSize: this.subPageSize
				})
				if (res.code === 200 && res.data) {
					const newList = res.data.items || []
					if (this.subPage === 1) {
						this.subordinateList = newList
					} else {
						this.subordinateList = [...this.subordinateList, ...newList]
					}
					this.subNoMore = newList.length < this.subPageSize
				}
			} catch (err) {
				console.error('获取下级列表失败:', err)
			} finally {
				this.subLoading = false
			}
		},
		loadMoreSubordinates() {
			if (this.subLoading || this.subNoMore) return
			this.subPage++
			this.loadSubordinates()
		},
		// ==================== 赠送购买相关 ====================
		getCurrentAgentBest(list) {
			if (!this.dis || !this.dis.card_list || this.dis.card_list.length === 0) return null
			const ownedIds = new Set(this.dis.card_list.map(item => item.agentId))
			let bestLevel = null
			let bestPrice = 0
			let bestSortOrder = null
			list.forEach(pkg => {
				if (ownedIds.has(pkg.id)) {
					const level = pkg.agentLevel || 99
					const price = Number(pkg.activityPrice) || 0
					const sort = pkg.sortOrder != null ? pkg.sortOrder : 0
					if (bestLevel === null || level < bestLevel || (level === bestLevel && price > bestPrice)) {
						bestLevel = level
						bestPrice = price
					}
					// 取最大的 sortOrder（数字越大 = 等级越高）
					if (bestSortOrder === null || sort > bestSortOrder) {
						bestSortOrder = sort
					}
				}
			})
			return bestLevel !== null ? { level: bestLevel, price: bestPrice, sortOrder: bestSortOrder } : null
		},
		filterAndSortAgentPackages(allPackages) {
			const best = this.getCurrentAgentBest(allPackages)
			if (!best) return allPackages
			const currentSort = best.sortOrder != null ? best.sortOrder : 0
			const filtered = allPackages.filter(pkg => {
				const level = pkg.agentLevel || 99
				const sort = pkg.sortOrder != null ? pkg.sortOrder : 0

				// 保留 agentLevel 判断
				if (level < best.level) return false

				// 不同 agentLevel 且更低 → 显示
				if (level > best.level) return true

				// 同一 agentLevel 内：只显示 sortOrder 小于等于自己的
				return sort <= currentSort
			})
			return filtered
		},
		async openTransferDialog(user) {
			this.transferTarget = user
			this.giftCardType = 1
			this.giftQuantity = 1
			this.giftPaymentMethod = 2
			this.giftSelectedPackage = null
			this.giftPackageList = []
			// 加载佣金余额
			try {
				const summary = await this.$get('/commission/summary')
				if (summary.code === 200 && summary.data) {
					this.commissionBalance = summary.data.availableBalance || 0
				}
			} catch (e) {
				this.commissionBalance = 0
			}
			// 加载套餐列表
			await this.loadGiftPackages()
			this.showTransferPopup = true
			this.$nextTick(() => {
				this.$refs.transferPopup.open()
			})
		},
		closeTransferPopup() {
			this.$refs.transferPopup.close()
			this.showTransferPopup = false
		},
		async switchGiftCardType(type) {
			this.giftCardType = type
			this.giftSelectedPackage = null
			await this.loadGiftPackages()
		},
		async loadGiftPackages() {
			try {
				if (this.giftCardType === 1) {
					const res = await this.$get('/membership/agent/packagelist')
					if (res.code === 200 && res.data) {
						this.giftPackageList = res.data
					} else {
						this.giftPackageList = []
					}
				} else {
					const res = await this.$get('/membership/agent/agentpackagelist')
					if (res.code === 200 && res.data) {
						this.giftPackageList = this.filterAndSortAgentPackages(res.data)
					} else {
						this.giftPackageList = []
					}
				}
			} catch (err) {
				this.giftPackageList = []
				console.error('加载套餐列表失败:', err)
			}
		},
		async confirmGiftPurchase() {
			if (!this.giftSelectedPackage) {
				uni.showToast({ title: '请选择套餐', icon: 'none' })
				return
			}
			if (this.giftCardType === 2 && this.getGiftBasePrice(this.giftSelectedPackage) <= 0) {
				uni.showToast({ title: '售价未配置，暂不可购买', icon: 'none' })
				return
			}
			this.transferLoading = true
			try {
				// 微信支付需要先获取code
				let wxCode = ''
				if (this.giftPaymentMethod === 1) {
					// #ifdef APP-PLUS
					await this.launchGiftBridgePay()
					return
					// #endif
					// #ifdef MP-WEIXIN
					const loginRes = await new Promise((resolve, reject) => {
						uni.login({ provider: 'weixin', success: resolve, fail: reject })
					})
					wxCode = loginRes.code || ''
					await this.buyByMpVirtualPay(wxCode)
					// #endif
					// #ifndef MP-WEIXIN
					// 非微信小程序环境，直接调用佣金支付接口
					await this.fetchGiftPurchageApi(wxCode)
					// #endif
				} else {
					// 所有的佣金支付走/agent/gift-purchase
					await this.fetchGiftPurchageApi(wxCode)
				}


			} catch (err) {
				uni.showToast({ title: '操作失败: ' + (err.message || '网络错误'), icon: 'none' })
			} finally {
				this.transferLoading = false
			}
		},
		/**
		 *  小程序环境走虚拟支付
		 * @param wxCode 
		 */
		async buyByMpVirtualPay(wxCode) {
			const packageId = this.getGiftPackageId()
			const targetUserId = this.getTransferTargetUserId()
			const res = await this.$post(`/virtualPayment/purchase`, {
				"orderType": 6, // 卡密赠送
				wxCode,
				packageId: packageId,
				quantity: this.giftQuantity,
				cardType: this.giftCardType,
				targetUserId: targetUserId
			});
			if (res.code === 200 && res.data && res.data.paySign) {
				// 微信支付 — 调起支付
				const paymentData = res.data
				const totalAmount = paymentData.activitySellingPrice * paymentData.quantity
				if (totalAmount < 100) {
					const deviceInfo = uni.getDeviceInfo();
					if (deviceInfo.romName == 'ios') {
						uni.showModal({
							title: '提示',
							content: '苹果设备虚拟支付最低 1元',
							showCancel: true
						});
						return;
					}
				}
				uni.requestVirtualPayment({
					signData: paymentData.signData,
					mode: 'short_series_goods',
					paySig: paymentData.paySign,
					signature: paymentData.signature,
					success: () => {
						uni.showToast({ title: '赠送成功', icon: 'success' })
						this.closeTransferPopup()
						this.$get("/membership/agent/dis", {}, { showLoading: false }).then(res => { if (res.code === 200 && res.data) this.dis = res.data }).catch(() => { })
					},
					fail: (err) => {
						if (err.errMsg && err.errMsg.includes('cancel')) {
							uni.showToast({ title: '已取消支付', icon: 'none' })
						} else {
							uni.showToast({ title: '支付失败', icon: 'none' })
						}
					}
				})
			} else {
				uni.showToast({ title: res.message || '赠送失败', icon: 'none', duration: 3000 })
			}
		},
		async fetchGiftPurchageApi(wxCode) {
			const packageId = this.getGiftPackageId()
			const targetUserId = this.getTransferTargetUserId()
			const codeParam = wxCode ? `?code=${wxCode}` : ''
			const res = await this.$post('/agent/gift-purchase' + codeParam, {
				targetUserId: targetUserId,
				packageId: packageId,
				cardType: this.giftCardType,
				quantity: this.giftQuantity,
				paymentMethod: this.giftPaymentMethod
			})

			if (res.code === 200 && res.data) {
				if (res.data.needPay && res.data.paymentParams) {
					// 微信支付 — 调起支付
					const paymentData = res.data.paymentParams
					const packageValue = paymentData.packageStr || paymentData.package || paymentData.packageValue
					uni.requestPayment({
						provider: 'wxpay',
						timeStamp: paymentData.timeStamp || paymentData.timestamp,
						nonceStr: paymentData.nonceStr,
						package: packageValue,
						signType: paymentData.signType || 'MD5',
						paySign: paymentData.paySign,
						success: () => {
							uni.showToast({ title: '赠送成功', icon: 'success' })
							this.closeTransferPopup()
							this.$get("/membership/agent/dis", {}, { showLoading: false }).then(res => { if (res.code === 200 && res.data) this.dis = res.data }).catch(() => { })
						},
						fail: (err) => {
							if (err.errMsg && err.errMsg.includes('cancel')) {
								uni.showToast({ title: '已取消支付', icon: 'none' })
							} else {
								uni.showToast({ title: '支付失败', icon: 'none' })
							}
						}
					})
				} else {
					// 佣金支付 — 直接完成
					uni.showToast({ title: '赠送成功', icon: 'success' })
					this.closeTransferPopup()
					this.$get("/membership/agent/dis", {}, { showLoading: false }).then(res => { if (res.code === 200 && res.data) this.dis = res.data }).catch(() => { })
				}
			} else {
				uni.showToast({ title: res.message || '赠送失败', icon: 'none', duration: 3000 })
			}
		}
	}
}
</script>

<style lang="scss" scoped>
.card-container {
	padding-bottom: 100px;
	background-color: #f5f5f5;
	min-height: 100vh;
}

.card-stats-header {
	display: flex;
	justify-content: space-around;
	padding: 30rpx;
	background-color: #45A3FD;
	color: #fff;

	.stat-item {
		text-align: center;

		.stat-label {
			font-size: 28rpx;
			display: block;
			margin-bottom: 10rpx;
			color: #fff;
		}

		.stat-value {
			font-size: 40rpx;
			font-weight: bold;
			color: #fff;
		}
	}
}

.card-header {
	padding: 20rpx 30rpx;
	background-color: #45A3FD;
	color: #fff;

	.header-title {
		font-size: 36rpx;
		font-weight: bold;
	}

	.header-subtitle {
		font-size: 24rpx;
		opacity: 0.8;
		margin-top: 10rpx;
		display: block;
	}
}

.action-bar {
	display: flex;
	justify-content: space-between;
	align-items: center;
	padding: 20rpx 30rpx;
	background-color: #fff;
	margin-top: 20rpx;

	.select-all {
		display: flex;
		align-items: center;
		font-size: 28rpx;
	}

	.copy-btn {
		background-color: #45A3FD;
		color: #fff;
		border-radius: 6rpx;
		padding: 0 30rpx;
		height: 50rpx;
		line-height: 50rpx;
		font-size: 26rpx;

		&[disabled] {
			opacity: 0.6;
		}
	}
}

.filter-container {
	position: relative;

	.filter-btn {
		display: flex;
		align-items: center;
		padding: 0 20rpx;
		height: 50rpx;
		background-color: #f5f5f5;
		border-radius: 6rpx;
		font-size: 26rpx;
		color: #333;

		.arrow {
			margin-left: 10rpx;
			font-size: 20rpx;
			transition: transform 0.3s;

			&.open {
				transform: rotate(180deg);
			}
		}
	}

	.filter-dropdown {
		position: absolute;
		top: 60rpx;
		right: 0;
		background-color: #fff;
		border-radius: 8rpx;
		box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.15);
		z-index: 100;
		min-width: 120rpx;

		.filter-option {
			padding: 20rpx 30rpx;
			font-size: 26rpx;
			color: #333;
			border-bottom: 1rpx solid #f0f0f0;

			&:last-child {
				border-bottom: none;
			}

			&.active {
				color: #45A3FD;
				background-color: #f0f9ff;
			}

			&:active {
				background-color: #e6f7ff;
			}
		}
	}
}

.card-list {
	height: calc(100vh - 280rpx);

	.card-item {
		display: flex;
		flex-direction: column;
		padding: 25rpx 30rpx;
		background-color: #fff;
		margin-top: 20rpx;
		border-radius: 10rpx;

		.card-main {
			display: flex;
			justify-content: space-between;
			align-items: center;
		}

		.card-left {
			display: flex;
			align-items: center;

			.card-info {
				margin-left: 20rpx;

				.card-no {
					display: block;
					font-size: 28rpx;
					color: #333;
				}

				.card-type-tag {
					display: inline-block;
					font-size: 20rpx;
					color: #fff;
					background-color: #45A3FD;
					border-radius: 6rpx;
					padding: 2rpx 12rpx;
					margin-top: 6rpx;

					&.agent {
						background-color: #e67e22;
					}
				}

				.card-pwd {
					display: block;
					font-size: 24rpx;
					color: #999;
					margin-top: 10rpx;
				}
			}
		}

		.card-right {
			display: flex;
			flex-direction: column;
			align-items: flex-end;
			flex-shrink: 0;

			.card-status {
				font-size: 24rpx;
				color: #f56c6c;

				&.active {
					color: #45A3FD;
				}
			}

			.copy-btn {
				background-color: #f0f9f1;
				color: #45A3FD;
				border-radius: 6rpx;
				padding: 0 20rpx;
				height: 40rpx;
				line-height: 40rpx;
				font-size: 22rpx;
				margin-top: 15rpx;
			}
		}

		.activated-user-row {
			display: flex;
			align-items: center;
			margin-top: 18rpx;
			padding-top: 18rpx;
			border-top: 1rpx solid #f0f0f0;

			.activated-label {
				font-size: 22rpx;
				color: #999;
				margin-right: 16rpx;
				flex-shrink: 0;
			}

			.activated-detail {
				display: flex;
				align-items: center;
				flex: 1;
				min-width: 0;

				.activated-avatar {
					width: 56rpx;
					height: 56rpx;
					border-radius: 50%;
					flex-shrink: 0;
					border: 1rpx solid #eee;
				}

				.activated-avatar-placeholder {
					width: 56rpx;
					height: 56rpx;
					border-radius: 50%;
					background: linear-gradient(135deg, #a8c8f0, #7fb3e8);
					flex-shrink: 0;
					display: flex;
					align-items: center;
					justify-content: center;

					.placeholder-text {
						font-size: 24rpx;
						color: #fff;
						font-weight: bold;
					}
				}

				.activated-text {
					margin-left: 14rpx;
					display: flex;
					flex-direction: column;
					min-width: 0;

					.activated-name {
						font-size: 24rpx;
						color: #333;
						font-weight: 500;
						overflow: hidden;
						text-overflow: ellipsis;
						white-space: nowrap;
					}

					.activated-id {
						font-size: 20rpx;
						color: #aaa;
						margin-top: 4rpx;
					}
				}
			}
		}
	}

	.empty-state {
		display: flex;
		flex-direction: column;
		align-items: center;
		padding: 100rpx 0;

		.empty-img {
			width: 200rpx;
			height: 200rpx;
			opacity: 1;
		}

		.empty-text {
			font-size: 28rpx;
			color: #999;
			margin: 30rpx 0;
		}

		.buy-btn {
			background-color: #45A3FD;
			color: #fff;
			border-radius: 50rpx;
			padding: 0 60rpx;
			height: 70rpx;
			line-height: 70rpx;
			font-size: 30rpx;
		}
	}
}

.card-list .load-more {
	text-align: center;
	padding: 30rpx;
	font-size: 26rpx;
	color: #999;
}

.footer-bar {
	position: fixed;
	bottom: 0;
	left: 0;
	right: 0;
	height: 100rpx;
	background-color: #fff;
	display: flex;
	align-items: center;
	justify-content: center;
	box-shadow: 0 -2rpx 10rpx rgba(0, 0, 0, 0.1);

	.buy-btn {
		background-color: #45A3FD;
		color: #fff;
		border-radius: 50rpx;
		width: 80%;
		height: 70rpx;
		line-height: 70rpx;
		font-size: 30rpx;

		&:active {
			background-color: #7aaddd;
		}
	}
}

// ==================== Tab栏 ====================
.tab-bar {
	display: flex;
	background-color: #fff;
	border-bottom: 1rpx solid #eee;

	.tab-item {
		flex: 1;
		text-align: center;
		padding: 24rpx 0;
		font-size: 30rpx;
		color: #666;
		position: relative;

		&.active {
			color: #45A3FD;
			font-weight: bold;

			&::after {
				content: '';
				position: absolute;
				bottom: 0;
				left: 30%;
				width: 40%;
				height: 4rpx;
				background-color: #45A3FD;
				border-radius: 2rpx;
			}
		}
	}
}

// ==================== 下级代理商列表 ====================
.subordinate-scroll {
	height: calc(100vh - 200rpx);
}

.subordinate-list {
	padding: 20rpx;

	.subordinate-item {
		display: flex;
		align-items: center;
		background-color: #fff;
		padding: 24rpx;
		border-radius: 12rpx;
		margin-bottom: 16rpx;

		.sub-avatar {
			margin-right: 20rpx;

			.avatar-img {
				width: 80rpx;
				height: 80rpx;
				border-radius: 50%;
			}

			.avatar-placeholder {
				width: 80rpx;
				height: 80rpx;
				border-radius: 50%;
				background-color: #e0e0e0;
			}
		}

		.sub-info {
			flex: 1;
			display: flex;
			flex-direction: column;

			.sub-name {
				font-size: 30rpx;
				font-weight: bold;
				color: #333;
				margin-bottom: 6rpx;
			}

			.sub-level {
				font-size: 22rpx;
				color: #ff9800;
				margin-bottom: 4rpx;
			}

			.sub-package {
				font-size: 22rpx;
				color: #999;
			}
		}

		.sub-actions {
			.transfer-btn {
				background-color: #45A3FD;
				color: #fff;
				font-size: 24rpx;
				border-radius: 30rpx;
				padding: 0 24rpx;
				height: 56rpx;
				line-height: 56rpx;
			}
		}
	}

	.load-more {
		text-align: center;
		padding: 30rpx;
		font-size: 26rpx;
		color: #999;
	}
}

// ==================== 赠送卡密弹窗 ====================
.transfer-popup {
	background-color: #fff;
	border-radius: 24rpx 24rpx 0 0;
	padding: 30rpx;
	max-height: 80vh;
	overflow-y: auto;

	.popup-header {
		display: flex;
		justify-content: space-between;
		align-items: center;
		margin-bottom: 30rpx;

		.popup-title {
			font-size: 32rpx;
			font-weight: bold;
			color: #333;
		}

		.popup-close {
			font-size: 36rpx;
			color: #999;
			padding: 10rpx;
		}
	}

	.select-label {
		font-size: 28rpx;
		font-weight: bold;
		color: #333;
		margin-bottom: 16rpx;
		display: block;
	}

	.card-type-select {
		margin-bottom: 24rpx;

		.type-options {
			display: flex;
			gap: 16rpx;

			.type-option {
				flex: 1;
				padding: 20rpx;
				border: 2rpx solid #e0e0e0;
				border-radius: 12rpx;
				font-size: 28rpx;
				color: #333;
				text-align: center;

				&.active {
					border-color: #45A3FD;
					background-color: #f0f9ff;
					color: #45A3FD;
				}
			}
		}
	}

	.package-select {
		margin-bottom: 24rpx;

		.package-list {
			max-height: 300rpx;
		}

		.package-option {
			display: flex;
			align-items: center;
			justify-content: space-between;
			padding: 20rpx 16rpx;
			border-bottom: 1rpx solid #f5f5f5;

			&.active {
				background-color: #f0f9ff;
			}

			.package-info {
				flex: 1;
				display: flex;
				justify-content: space-between;
				align-items: center;
				margin-right: 16rpx;

				.package-name {
					font-size: 28rpx;
					color: #333;
				}

				.package-price-row {
					display: flex;
					align-items: baseline;
				}

				.package-price {
					font-size: 28rpx;
					color: #f56c6c;
					font-weight: bold;
				}

				.package-original-price {
					font-size: 22rpx;
					color: #999;
					text-decoration: line-through;
					margin-left: 8rpx;
				}
			}

			.package-radio {
				.radio-dot {
					width: 32rpx;
					height: 32rpx;
					border-radius: 50%;
					border: 2rpx solid #ddd;

					&.checked {
						border-color: #45A3FD;
						background-color: #45A3FD;
						box-shadow: inset 0 0 0 4rpx #fff;
					}
				}
			}
		}
	}

	.quantity-select {
		margin-bottom: 24rpx;
		display: flex;
		justify-content: space-between;
		align-items: center;

		.quantity-control {
			display: flex;
			align-items: center;

			.qty-btn {
				width: 56rpx;
				height: 56rpx;
				border: 2rpx solid #ddd;
				border-radius: 8rpx;
				display: flex;
				align-items: center;
				justify-content: center;
				font-size: 32rpx;
				color: #333;

				&:active {
					background-color: #f0f0f0;
				}
			}

			.qty-value {
				min-width: 80rpx;
				text-align: center;
				font-size: 32rpx;
				font-weight: bold;
				color: #333;
			}
		}
	}

	.payment-select {
		margin-bottom: 24rpx;

		.payment-options {
			display: flex;
			flex-direction: column;
			gap: 12rpx;

			.pay-option {
				padding: 20rpx;
				border: 2rpx solid #e0e0e0;
				border-radius: 12rpx;
				font-size: 26rpx;
				color: #333;
				text-align: center;

				&.active {
					border-color: #45A3FD;
					background-color: #f0f9ff;
					color: #45A3FD;
				}
			}
		}
	}

	.cost-summary {
		display: flex;
		justify-content: space-between;
		align-items: center;
		padding: 20rpx;
		background-color: #f9f9f9;
		border-radius: 8rpx;
		margin-bottom: 24rpx;
		font-size: 28rpx;

		.cost-amount {
			color: #f56c6c;
			font-weight: bold;
		}
	}

	.confirm-transfer-btn {
		width: 100%;
		background-color: #45A3FD;
		color: #fff;
		border-radius: 50rpx;
		height: 80rpx;
		line-height: 80rpx;
		font-size: 30rpx;

		&[disabled] {
			opacity: 0.6;
		}
	}
}
</style>
