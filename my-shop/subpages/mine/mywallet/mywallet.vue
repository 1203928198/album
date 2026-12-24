<template>
	<view>
	<view v-if="!pageInitialized" class="wallet-initial-state" @click="initialError && initPage()">
		<text>{{ initialError ? '加载失败，点击重试' : '加载中…' }}</text>
	</view>
	<scroll-view v-else scroll-y class="commission-container" :style="{ height: '100vh' }"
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
		<!-- 标签栏 -->
		<view class="nav-tabs">
			<view
				v-if="hasMerchant"
				class="nav-tab-item"
				:class="{active: activeTab === 0}"
				@click="switchTab(0)"
			>
				<text>自营收入</text>
				<view class="nav-tab-line" v-if="activeTab === 0"></view>
			</view>
			<view
				class="nav-tab-item"
				:class="{active: activeTab === 1}"
				@click="switchTab(1)"
			>
				<text>佣金收入</text>
				<view class="nav-tab-line" v-if="activeTab === 1"></view>
			</view>
		</view>

		<!-- 收入概览 -->
		<view class="income-overview">
			<!-- 自营收入内容 -->
			<view v-if="hasMerchant && activeTab === 0" class="income-content">
				<!-- 余额卡片 -->
				<view class="balance-card">
					<view class="balance-card-top">
						<text class="balance-card-label">账户总金额</text>
						<text class="balance-card-amount">¥ {{ selfTotal }}</text>
					</view>
					<view class="balance-card-bottom">
						<view class="balance-card-stat">
							<text class="stat-label">可提现金额</text>
							<text class="stat-amount">¥ {{ selfBalance }}</text>
						</view>
						<view class="balance-card-divider"></view>
						<view class="balance-card-stat" @click="showSettlementCycle">
							<view class="stat-label-wrap">
								<text class="stat-label">待结算金额</text>
								<u-icon name="question-circle" color="#999" size="24"></u-icon>
							</view>
							<text class="stat-amount">¥ {{ selfFrozen }}</text>
						</view>
					</view>
				</view>

				<view class="detail-item" @click="navigateTo('bankCardList')">
					<view class="label">银行卡管理</view>
					<view class="right-content">
						<text class="bank-info">{{ defaultBankCard || '未绑定银行卡' }}</text>
						<u-icon name="arrow-right" size="24" color="#999"></u-icon>
					</view>
				</view>
				
				<view class="action-buttons">
					<!-- <button class="button-item payouts-btn" @click="handleRecharge">充值</button> -->
					<button class="button-item withdraw-btn full-width" @click="handleWithdraw">提现</button>
					<!-- <button class="button-item withdraw-btn" @click="navigateTo('maincertification')">更换实名</button> -->
				</view>
			</view>

			<!-- 佣金收入内容 -->
			<view v-if="activeTab === 1" class="income-content">
				<!-- 佣金卡片 -->
				<view class="balance-card">
					<view class="balance-card-top">
						<text class="balance-card-label">佣金总金额</text>
						<text class="balance-card-amount">¥ {{ commissionTotal }}</text>
					</view>
					<view class="balance-card-bottom">
						<view class="balance-card-stat">
							<text class="stat-label">可提现佣金</text>
							<text class="stat-amount">¥ {{ commissionBalance }}</text>
						</view>
						<view class="balance-card-divider"></view>
						<view class="balance-card-stat" @click="showCommissionSettlementCycle">
							<view class="stat-label-wrap">
								<text class="stat-label">待结算佣金</text>
								<u-icon name="question-circle" color="#999" size="24"></u-icon>
							</view>
							<text class="stat-amount">¥ {{ pendingCommission }}</text>
						</view>
					</view>
				</view>

				<view class="account-section">
					<view class="account-row">
						<text class="account-label">收款账户</text>
						<view class="account-info" v-if="wechatBound">
							<image :src="userAvatar || '/static/default-avatar.png'" class="account-avatar" mode="aspectFill" @error="onUserAvatarError"></image>
							<text class="account-name">{{ userNickname }}</text>
						</view>
						<view class="account-info" v-else @click="bindWechat">
							<text class="bind-btn">绑定微信</text>
						</view>
					</view>
					<text class="account-tip">默认提现至您登录微微云相册的微信</text>
				</view>

				<view class="action-buttons">
						<button class="button-item withdraw-btn full-width" @click="handleWithdraw">提现</button>
					</view>
			</view>
		</view>

		<!-- 收支明细 -->
		<view class="record-section">
			<view class="section-header">
				<template v-if="activeTab === 1">
					<!-- 佣金tab：子tab切换 -->
					<view class="sub-tabs">
						<text class="sub-tab" :class="{active: commissionSubTab === 1}" @click="switchCommissionSubTab(1)">提现记录</text>
						<text class="sub-tab" :class="{active: commissionSubTab === 0}" @click="switchCommissionSubTab(0)">佣金明细</text>
					</view>
				</template>
				<template v-else>
					<text class="title">收支明细</text>
				</template>
				<text class="more" @click="goDetail">查看更多</text>
			</view>

			<view class="record-list" v-if="activeTab === 0">
				<view class="record-item" v-for="(item, index) in recentRecords" :key="index" @click="showTransactionDetail(item)">
					<view class="record-left">
						<image class="record-avatar" :src="walletAvatar(item.userAvatar)" @error="onRecordAvatarError(item, 'userAvatar')" mode="aspectFill"></image>
						<view class="record-info">
							<text class="record-title">{{ item.title }}</text>
							<text class="record-time" v-if="item.createTime">{{ item.businessType === 4 || item.recordType === 'withdraw' ? '申请时间' : '交易时间' }}: {{ item.createTime }}</text>
							<text class="record-time" v-if="item.completeTime">完成: {{ item.completeTime }}</text>
						</view>
					</view>
					<view class="record-right">
						<text class="record-amount" :style="{color: item.amountColor}">{{ item.amount }}</text>
						<text class="record-status" :style="{color: item.statusColor}">{{ item.statusText }}</text>
					</view>
				</view>
				<view class="record-empty" v-if="recentRecords.length === 0">
					<text>暂无记录</text>
				</view>
			</view>

			<!-- 佣金明细子tab -->
			<view class="record-list" v-if="activeTab === 1 && commissionSubTab === 0">
				<view class="record-item" v-for="(item, index) in recentCommissions" :key="index">
					<view class="record-left">
						<image class="record-avatar" :src="walletAvatar(item.userAvatar)" @error="onRecordAvatarError(item, 'userAvatar')" mode="aspectFill"></image>
						<view class="record-info">
							<text class="record-title">{{ item.userNickname || item.sourceDescription }}</text>
							<text class="record-desc">{{ item.sourceDescription }}</text>
							<text class="record-time">{{ formatTime(item.createTime) }}</text>
						</view>
					</view>
					<view class="record-right">
						<text class="record-amount" :style="{color: (item.status === 2 || item.status === 3) ? '#F56C6C' : '#FF6A00'}">
							{{ (item.status === 2 || item.status === 3) ? '-' : '+' }}{{ formatMoney(item.commissionAmount) }}
						</text>
						<text class="record-status" :style="{color: getCommissionStatusColor(item.status)}">{{ item.statusText }}</text>
					</view>
				</view>
				<view class="record-empty" v-if="recentCommissions.length === 0">
					<text>暂无佣金记录</text>
				</view>
			</view>

			<!-- 提现记录子tab -->
			<view class="record-list" v-if="activeTab === 1 && commissionSubTab === 1">
				<view class="record-item withdraw-record-item" v-for="(item, index) in withdrawRecords" :key="index">
					<view class="record-left">
						<image class="record-avatar" :src="walletAvatar(item.avatarUrl)" @error="onRecordAvatarError(item, 'avatarUrl')" mode="aspectFill"></image>
						<view class="record-info">
							<text class="record-title">{{ item.nickname || '佣金提现' }}</text>
							<text class="record-time">申请：{{ formatTime(item.createTime) }}</text>
							<text class="record-time" v-if="item.completeTime">到账：{{ formatTime(item.completeTime) }}</text>
							<text class="record-time reject-reason" v-if="item.status === 3 && item.rejectReason">原因: {{ item.rejectReason }}</text>
							<text class="record-time confirm-tip" v-if="item.needConfirm">待确认收款，请点击按钮</text>
						</view>
					</view>
					<view class="record-right">
						<text class="record-amount" style="color: #F56C6C;">-{{ formatMoney(item.withdrawAmount) }}</text>
						<text class="record-status" :style="{color: getWithdrawStatusColor(item.status)}">{{ item.statusDesc }}</text>
						<view class="confirm-btn" v-if="item.needConfirm" @click.stop="confirmTransfer(item)">
							<text>确认收款</text>
						</view>
					</view>
				</view>
				<view class="record-empty" v-if="withdrawRecords.length === 0">
					<text>暂无提现记录</text>
				</view>
			</view>
		</view>
	</scroll-view>
	</view>
</template>

<script>
    import { showWithdrawalPopup } from '@/utils/withdrawalPopup.js';
    import { normalizeImageUrl } from '@/utils/imageUrl.js';
    import { uploadUrl } from '@/utils/BaseUrl.js';
	import { loadBankCardsPrefetch } from '@/utils/bankCardPrefetch.js';
	export default {
		data() {
			return {
				pageInitialized: false,
				initialError: false,
				walletRefreshPending: false,
				activeTab: 0, // 0-自营收入 1-佣金收入
				commissionSubTab: 1, // 0-佣金明细 1-提现记录
				hasMerchant: false, // 是否已进件成功
				selfBalance: '0.00', // 自营账户余额（可用余额）
				selfFrozen: '0.00', // 自营待结算（冻结余额）
				commissionBalance: '0.00', // 可提现佣金
				pendingCommission: '0.00', // 待结算佣金
				defaultBankCard: '',
				recentRecords: [],
				recentCommissions: [],
				withdrawRecords: [],
				loading: false,
				// 微信绑定状态和用户信息
				wechatBound: true,
				userAvatar: '',
				userNickname: '',
				defaultAvatar: '/static/default-avatar.png'
			}
		},
		computed: {
			// 账户总金额 = 可用余额 + 冻结余额
			selfTotal() {
				const balance = parseFloat(this.selfBalance) || 0;
				const frozen = parseFloat(this.selfFrozen) || 0;
				return (balance + frozen).toFixed(2);
			},
			// 佣金总金额 = 可提现佣金 + 待结算佣金
			commissionTotal() {
				const balance = parseFloat(this.commissionBalance) || 0;
				const pending = parseFloat(this.pendingCommission) || 0;
				return (balance + pending).toFixed(2);
			}
		},
		onLoad() {
			uni.$on('wallet-balance-synced', this.loadData);
			this.initPage();
		},
		onShow() {
            if (!this.pageInitialized) return;
            this.loadWithdrawInstructions();
			this.prefetchBankCards();
			// 从提现页面或其他页面返回时刷新数据
			this.loadData();
			if (this.activeTab === 1) {
				this.loadCommissionRecords();
				if (this.commissionSubTab === 1) {
					this.loadWithdrawRecords();
				}
			}
		},
		onUnload() {
			uni.$off('wallet-balance-synced', this.loadData);
		},
		methods: {
            loadWithdrawInstructions() {
                return showWithdrawalPopup(this, this.activeTab === 0 ? 1 : 2);
            },
			applyWalletRecords(field, records) {
				if (JSON.stringify(this[field]) !== JSON.stringify(records)) this[field] = records;
			},
			prefetchBankCards() {
				loadBankCardsPrefetch((...args) => this.$get(...args)).catch(error => {
					if (!error.stale) console.error('预加载银行卡失败:', error);
				});
			},
            walletAvatar(value) {
                const url = value == null ? '' : String(value).trim();
                return (/^https?:\/\//i.test(url) ? url : normalizeImageUrl(url, uploadUrl)) || this.defaultAvatar;
            },
            onRecordAvatarError(item, field) {
                this.$set(item, field, '');
            },
			showTransactionDetail(item) {
				if (item.id) uni.navigateTo({ url: `/subpages/mywallet/recordDetail?id=${item.id}&recordType=${item.recordType || 'transaction'}` });
			},
			// 切换标签页
			switchTab(index) {
                const changed = this.activeTab !== index;
				this.activeTab = index;
                if (changed) this.loadWithdrawInstructions();
				this.loadData();
				if (index === 1) {
					this.loadCommissionRecords();
					if (this.commissionSubTab === 1) {
						this.loadWithdrawRecords();
					}
				}
			},
			
			// 下拉刷新入口（全局 mixin onScrollViewRefresh 调用）
			async refreshData() {
				return this.loadData();
			},
			// ✅ P1-PROFILE-6修复: 改进数据加载健壮性
			async loadData() {
                if (this.loading) { this.walletRefreshPending = true; return false; }
				this.loading = true;
				try {
					const res = await this.$get('/wallet/overview', {}, { showLoading: false, showError: false });

					if (res.code === 200 && res.data) {
						// 自营账户数据
						this.selfBalance = res.data.selfBalance || '0.00';
						this.selfFrozen = res.data.frozenAmount || '0.00'; // 冻结余额 = 待结算金额

						// 佣金账户数据
						this.commissionBalance = res.data.commissionBalance || '0.00';
						this.pendingCommission = res.data.pendingCommission || '0.00';

						// 银行卡信息
						this.defaultBankCard = res.data.defaultBankCard || '';

						// ✅ 最近交易记录（转换格式）- 增强验证
						if (res.data.recentRecords &&
						    Array.isArray(res.data.recentRecords) &&
						    res.data.recentRecords.length > 0) {
							this.applyWalletRecords('recentRecords', res.data.recentRecords.map(record => ({
								id: record.id,
								recordType: record.recordType || 'transaction',
								businessType: record.businessType,
								userAvatar: record.userAvatar,
								title: record.description || record.title || '未知交易',
								createTime: record.createTime || '',
								completeTime: '',
								amount: record.amount,
								amountColor: record.amountColor || (record.transactionType === 1 ? '#FF6A00' : '#09BB07'),
								typeIcon: 'wallet',
								typeColor: record.typeColor || this.getTypeColor(record.businessType),
								// 优先使用后端返回的 statusText/statusColor，保持与管理后台一致
								statusText: record.statusText || this.getStatusName(record.status),
								statusColor: record.statusColor || this.getStatusColor(record.status)
							})));
						} else {
							// ✅ 明确设置为空数组
							this.applyWalletRecords('recentRecords', []);
						}
						return true;
					} else {
						throw new Error(res.message || '数据加载失败');
					}
				} catch (error) {
					console.error('加载钱包数据失败:', error);
					// 首次失败显示重试入口，后续失败保留已展示内容。
					return false;
				} finally {
					this.loading = false;
					if (this.walletRefreshPending) {
						this.walletRefreshPending = false;
						this.loadData();
					}
				}
			},

			// 格式化金额显示
			formatAmount(amount, transactionType) {
				const prefix = transactionType === 1 ? '+' : '-';
				return `${prefix}${amount}`;
			},

			// 格式化金额为2位小数
			formatMoney(val) {
				if (val === null || val === undefined) return '0.00';
				return parseFloat(val).toFixed(2);
			},

			// 格式化时间：2026-02-21T14:30:00 → 2026-02-21 14:30:00
			formatTime(dateTime) {
				if (!dateTime) return '';
				const str = String(dateTime);
				// 处理 ISO 格式（含T）
				if (str.includes('T')) {
					return str.replace('T', ' ').substring(0, 19);
				}
				// 已是标准格式则截取前19位
				return str.substring(0, 19);
			},

			// 根据业务类型获取图标
			getTypeIcon(businessType) {
				const iconMap = {
					1: 'red-packet',      // 佣金收入
					2: 'shopping-cart',   // 商品销售
					3: 'rmb',             // 提现
					4: 'rmb-circle'         // 充值
				};
				return iconMap[businessType] || 'rmb-circle';
			},

			// 根据业务类型获取颜色
			getTypeColor(businessType) {
				const colorMap = {
					1: '#FF6A00',
					2: '#3a7bd5',
					3: '#09BB07',
					4: '#FF6A00'
				};
				return colorMap[businessType] || '#333';
			},

			// 获取状态名称（参考管理后台 /finance/withdrawal）
			getStatusName(status) {
				const statusMap = {
					1: '申请中',
					2: '审核通过',
					3: '审核拒绝',
					4: '打款中',
					5: '已完成',
					6: '已取消'
				};
				return statusMap[status] || '';
			},

			// 获取状态颜色（参考管理后台 /finance/withdrawal）
			getStatusColor(status) {
				const colorMap = {
					1: '#E6A23C',   // warning 黄色
					2: '#67C23A',   // success 绿色
					3: '#F56C6C',   // danger 红色
					4: '#409EFF',   // primary 蓝色
					5: '#67C23A',   // success 绿色
					6: '#909399'    // info 灰色
				};
				return colorMap[status] || '#999';
			},
			
			// 显示结算周期说明
			showSettlementCycle() {
				uni.showModal({
					title: '结算周期说明',
					content: '自营收入的结算周期为T+7，即订单完成后7个工作日内结算',
					showCancel: false
				});
			},

			// 显示佣金结算周期说明
				showCommissionSettlementCycle() {
					uni.showModal({
						title: '结算周期说明',
						content: '会员返现佣金结算周期为T+2（2天后结算到余额），交易订单佣金结算周期为T+10（10天后结算到余额）。如订单发生退款，对应佣金将被扣除。',
						showCancel: false
					});
				},

				// ✅ 提现按钮旁的重要提醒：点击展示提现须知（明显提醒用户，符合微信审核要求）
				showWithdrawTip() {
					let content = '';
					if (this.activeTab === 1) {
						content = '1. 佣金将打款至您登录微信所绑定的微信零钱\n2. 提现申请提交后一般即时到账，实际到账以微信零钱为准\n3. 提现申请提交后不可撤销，请确认无误后再操作';
					} else {
						content = '1. 提现申请预计1-3个工作日内处理完成，节假日顺延\n2. 单笔提现需满足最低限额要求，具体以提现页面为准\n3. 每日最多可提现3次\n4. 提现申请提交后不可撤销，请确认无误后再操作';
					}
					uni.showModal({
						title: '提现须知',
						content,
						showCancel: false
					});
				},

				// 加载最近佣金记录
			async loadCommissionRecords() {
				try {
					const res = await this.$get('/commission/detail/list', { page: 1, pageSize: 5 });
					if (res.code === 200 && res.data) {
						this.applyWalletRecords('recentCommissions', res.data.items || res.data.list || res.data.records || []);
					}
				} catch (e) {
					console.error('加载佣金记录失败:', e);
				}
			},

			// 佣金状态颜色
			getCommissionStatusColor(status) {
				const map = { 0: '#E6A23C', 1: '#67C23A', 2: '#F56C6C', 3: '#F56C6C' };
				return map[status] || '#999';
			},

			// 提现状态颜色
			getWithdrawStatusColor(status) {
				const map = {
					0: '#E6A23C',  // 待审核
					1: '#409EFF',  // 处理中
					2: '#67C23A',  // 已完成
					3: '#F56C6C',  // 已拒绝
					4: '#909399'   // 已取消
				};
				return map[status] || '#999';
			},

			// 切换佣金子tab
			switchCommissionSubTab(index) {
				this.commissionSubTab = index;
				if (index === 1 && this.withdrawRecords.length === 0) {
					this.loadWithdrawRecords();
				}
			},

			// 加载佣金提现记录
			async loadWithdrawRecords() {
				try {
					const res = await this.$get('/commission/withdraw/records', { page: 1, size: 5 });
					if (res.code === 200 && res.data) {
						this.applyWalletRecords('withdrawRecords', res.data.items || res.data.list || res.data.records || []);
					}
				} catch (e) {
					console.error('加载提现记录失败:', e);
				}
			},

			// 确认收款：获取packageInfo并调起微信确认
			async confirmTransfer(item) {
				uni.showLoading({ title: '加载中...' });
				try {
					const res = await this.$get(`/commission/withdraw/${item.id}/transfer-package`);
					uni.hideLoading();

					if (res.code !== 200 || !res.data) {
						uni.showToast({ title: res.message || '获取转账信息失败', icon: 'none' });
						return;
					}

					const { packageInfo, mchId, appId } = res.data;
					if (!packageInfo) {
						uni.showToast({ title: '转账信息不存在，请联系客服', icon: 'none' });
						return;
					}

					await this.callWechatConfirm(packageInfo, mchId, appId, item);
				} catch (error) {
					uni.hideLoading();
					console.error('获取转账确认信息失败:', error);
					uni.showToast({ title: '网络错误，请稍后重试', icon: 'none' });
				}
			},

			// 调用微信API确认收款
			callWechatConfirm(packageInfo, mchId, appId, item) {
				// #ifdef MP-WEIXIN
				return new Promise((resolve) => {
					if (wx.requestMerchantTransfer && typeof wx.requestMerchantTransfer === 'function') {
						wx.requestMerchantTransfer({
							mchId: mchId || '',
							appId: appId || '',
							package: packageInfo,
							success: (res) => {
								console.log('[V3] 用户确认收款成功:', res);
								uni.showModal({
									title: '收款确认成功',
									content: `您的佣金提现(¥${this.formatMoney(item.withdrawAmount)})已确认收款，请留意微信零钱到账`,
									showCancel: false,
									success: () => {
										this.loadWithdrawRecords();
										this.loadData();
									}
								});
								resolve();
							},
							fail: (err) => {
								console.error('[V3] 用户确认收款失败:', err);
								const errMsg = err.err_msg || err.message || '';
								if (errMsg.includes('cancel')) {
									uni.showModal({
										title: '提示',
										content: '您已取消确认收款。您可以稍后再次点击"确认收款"按钮完成操作。',
										showCancel: false
									});
								} else {
									uni.showModal({
										title: '确认收款失败',
										content: '请稍后再试，或在微信中查看并确认。',
										showCancel: false
									});
								}
								resolve();
							}
						});
					} else if (typeof WeixinJSBridge !== 'undefined' && typeof WeixinJSBridge.invoke === 'function') {
						WeixinJSBridge.invoke(
							'requestMerchantTransfer',
							{ mch_id: mchId || '', package_info: packageInfo },
							(res) => {
								if (res.err_msg === 'requestMerchantTransfer:ok') {
									uni.showModal({
										title: '收款确认成功',
										content: `您的佣金提现(¥${this.formatMoney(item.withdrawAmount)})已确认收款`,
										showCancel: false,
										success: () => {
											this.loadWithdrawRecords();
											this.loadData();
										}
									});
								} else {
									uni.showModal({
										title: '确认收款失败',
										content: '请稍后再试。',
										showCancel: false
									});
								}
								resolve();
							}
						);
					} else {
						uni.showToast({ title: '当前微信版本不支持，请升级微信', icon: 'none' });
						resolve();
					}
				});
				// #endif

				// #ifndef MP-WEIXIN
				uni.showModal({
					title: '提示',
					content: '请在微信小程序中确认收款',
					showCancel: false
				});
				return Promise.resolve();
				// #endif
			},

			// 查看更多 - 根据当前tab跳转不同页面
			goDetail() {
				if (this.activeTab === 1) {
					if (this.commissionSubTab === 1) {
						uni.navigateTo({ url: '/subpages/mywallet/commissionWithdrawRecords' });
					} else {
						uni.navigateTo({ url: '/subpages/mywallet/commissionDetail' });
					}
				} else {
					uni.navigateTo({ url: '/subpages/mywallet/incomeExpenseDetail' });
				}
			},
			
			// 充值
			handleRecharge() {
				uni.navigateTo({
					url: '/subpages/mywallet/recharge'
				});
			},

			// 提现
			handleWithdraw() {
				if (this.activeTab == 0) {
					// 自营收入提现
					if(parseFloat(this.selfBalance) <= 0) {
						uni.showToast({
							title: '无可提现金额',
							icon: 'none'
						});
						return;
					}
					// 自营提现需要绑定银行卡
					if(!this.defaultBankCard) {
						uni.showModal({
							title: '提示',
							content: '请先绑定银行卡',
							confirmText: '去绑定',
							success: (res) => {
								if(res.confirm) {
									this.navigateTo('bankCardList');
								}
							}
						});
						return;
					}
				} else {
					// 佣金提现到微信零钱，不需要银行卡
					if(parseFloat(this.commissionBalance) <= 0) {
						uni.showToast({
							title: '无可提现佣金',
							icon: 'none'
						});
						return;
					}
				}

				uni.navigateTo({
					url: '/subpages/mywallet/withdraw?accountType=' + (this.activeTab === 0 ? 1 : 2)
				});
			},
			
			// 页面跳转
			navigateTo(page) {
				const routes = {
					incomeExpenseDetail: '/subpages/mywallet/incomeExpenseDetail',
					bankCardList: '/subpages/mywallet/bankCardList',
					changeRealName: '/subpages/mywallet/changeRealName',
					maincertification: '/subpages/maincertification/maincertification'
				};

				if (routes[page]) {
					uni.navigateTo({
						url: routes[page]
					});
				}
			},

			// 查询进件状态
			async checkMerchantStatus() {
				try {
					const res = await this.$get('/merchant/onboard/userStatusAll', {}, { showLoading: false });
					if (res && res.data) {
						// 只要任意一个类型的 overallStatus 为 SUCCESS，就表示已进件成功
						const data = res.data;
						this.hasMerchant =
							data.PERSONAL?.overallStatus === 'SUCCESS' ||
							data.INDIVIDUAL?.overallStatus === 'SUCCESS' ||
							data.ENTERPRISE?.overallStatus === 'SUCCESS';

						// 如果未进件，默认显示佣金收入标签
						if (!this.hasMerchant) {
							this.activeTab = 1;
						}
					}
				} catch (e) {
					console.log('查询进件状态失败:', e);
					// 查询失败时默认不显示自营收入
					this.hasMerchant = false;
					this.activeTab = 1;
				}
			},

			// 初始化页面：进件状态与钱包数据并行读取，就绪后一次展示
			async initPage() {
				this.prefetchBankCards();
                this.loadUserInfo();
				this.initialError = false;
				const [, loaded] = await Promise.all([this.checkMerchantStatus(), this.loadData()]);
				if (!loaded) { this.initialError = true; return; }
                this.pageInitialized = true;
                this.loadWithdrawInstructions();
				this.checkWechatBound();
				if (this.activeTab === 1) {
					this.loadCommissionRecords();
					if (this.commissionSubTab === 1) {
						this.loadWithdrawRecords();
					}
				}
			},

			// 加载用户昵称和头像
			async loadUserInfo() {
				try {
					const res = await this.$get('/user/profile', {}, { showLoading: false });
					if (res && res.data) {
						this.userNickname = res.data.nickname || res.data.userName || '';
                        this.userAvatar = this.walletAvatar(res.data.avatarUrl || res.data.avatarName);
					}
				} catch (e) {
					console.error('加载用户信息失败:', e);
				}
			},
			onUserAvatarError() {
				this.userAvatar = '/static/default-avatar.png';
			},

			// 检查微信绑定状态
			async checkWechatBound() {
				try {
					const res = await this.$get('/user/wechat/bindStatus', {}, { showLoading: false });
					if (res.code === 200 && res.data) {
						this.wechatBound = !!res.data.bound;
					}
				} catch (e) {
					console.error('检查微信绑定状态失败:', e);
				}
			},

			// 绑定微信
			async bindWechat() {
				// #ifdef MP-WEIXIN
				try {
					const loginRes = await new Promise((resolve, reject) => {
						uni.login({ provider: 'weixin', success: resolve, fail: reject });
					});
					if (!loginRes.code) {
						uni.showToast({ title: '获取微信授权失败', icon: 'none' });
						return;
					}
					const res = await this.$post('/user/bindWechat', { code: loginRes.code });
					if (res.code === 200) {
						uni.showToast({ title: '微信绑定成功', icon: 'success' });
						this.wechatBound = true;
						this.loadUserInfo();
					} else {
						uni.showToast({ title: res.message || '绑定失败', icon: 'none' });
					}
				} catch (e) {
					console.error('绑定微信失败:', e);
					uni.showToast({ title: '绑定失败，请重试', icon: 'none' });
				}
				// #endif
				// #ifndef MP-WEIXIN
				uni.showToast({ title: '请在微信小程序中绑定', icon: 'none' });
				// #endif
			}
		}
	}
</script>

<style scoped>
.wallet-initial-state { padding: 100rpx 24rpx; text-align: center; color: #999; font-size: 26rpx; }
	.commission-container {
		width: 100%;
		box-sizing: border-box;
		padding: 0 15rpx;
		background-color: #f5f5f5;
		min-height: 100vh;
		padding-bottom: 30rpx;
	}

	/* 标签栏样式 - 参考订单页面 */
	.nav-tabs {
		display: flex;
		justify-content: center;
		background-color: #fff;
		border-bottom: 1rpx solid #f0f0f0;
		padding: 20rpx 0;
	}

	.nav-tab-item {
		padding: 0 30rpx;
		font-size: 30rpx;
		color: #666;
		position: relative;
		height: 80rpx;
		line-height: 80rpx;
	}

	.nav-tab-item.active {
		color: #3a7bd5;
		font-weight: bold;
	}

	.nav-tab-line {
		position: absolute;
		bottom: 0;
		left: 50%;
		transform: translateX(-50%);
		width: 60rpx;
		height: 4rpx;
		background-color: #3a7bd5;
		border-radius: 2rpx;
	}

	/* 收入概览 */
	.income-overview {
		background-color: #fff;
		border-radius: 12rpx;
		margin: 0 0 15rpx 0;
		overflow: hidden;
		box-shadow: 0 2rpx 8rpx rgba(0, 0, 0, 0.05);
	}

	.income-content {
		padding: 20rpx;
	}

	/* 余额卡片 */
	.balance-card {
		background: #fff;
		border-radius: 20rpx;
		padding: 40rpx 30rpx 30rpx;
		margin-bottom: 20rpx;
		box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.06);
	}

	.balance-card-top {
		text-align: center;
		padding-bottom: 30rpx;
	}

	.balance-card-label {
		font-size: 26rpx;
		color: #999;
		display: block;
		margin-bottom: 12rpx;
	}

	.balance-card-amount {
		font-size: 56rpx;
		font-weight: bold;
		color: #FF6A00;
	}

	.balance-card-bottom {
		display: flex;
		align-items: center;
		background: #f8f8f8;
		border-radius: 12rpx;
		padding: 24rpx 0;
	}

	.balance-card-stat {
		flex: 1;
		text-align: center;
	}

	.balance-card-stat .stat-label {
		font-size: 24rpx;
		color: #999;
		display: block;
		margin-bottom: 8rpx;
	}

	.stat-label-wrap {
		display: flex;
		align-items: center;
		justify-content: center;
		gap: 6rpx;
		margin-bottom: 8rpx;
	}

	.stat-label-wrap .stat-label {
		margin-bottom: 0;
	}

	.balance-card-stat .stat-amount {
		font-size: 32rpx;
		font-weight: bold;
		color: #333;
	}

	.balance-card-divider {
		width: 1rpx;
		height: 50rpx;
		background: #e0e0e0;
	}

	.balance-item {
		margin-bottom: 30rpx;
	}

	.balance-item .label {
		font-size: 28rpx;
		color: #999;
		margin-bottom: 10rpx;
	}

	.balance-item .amount {
		font-size: 48rpx;
		font-weight: bold;
		color: #FF6A00;
	}
	
	.detail-item {
		display: flex;
		justify-content: space-between;
		align-items: center;
		padding: 24rpx 0;
		border-bottom: 1rpx solid #f5f5f5;
	}
	
	.detail-item .label {
		font-size: 28rpx;
		color: #666;
		display: flex;
		align-items: center;
	}
	
	.detail-item .amount {
		font-size: 32rpx;
		color: #333;
	}
	
	.right-content {
		display: flex;
		align-items: center;
	}
	
	.bank-info {
		font-size: 28rpx;
		color: #999;
		margin-right: 15rpx;
	}

	.wechat-icon-small {
		width: 40rpx;
		height: 40rpx;
		margin-right: 10rpx;
	}

	.wechat-withdraw-info {
		border-bottom: none;
	}
	
	.account-section {
		padding: 20rpx 0;
		border-top: 1rpx solid #f5f5f5;
	}

	.account-row {
		display: flex;
		align-items: center;
		justify-content: space-between;
	}

	.account-label {
		font-size: 28rpx;
		color: #666;
	}

	.account-info {
		display: flex;
		align-items: center;
		gap: 16rpx;
	}

	.account-avatar {
		width: 56rpx;
		height: 56rpx;
		border-radius: 50%;
	}

	.account-name {
		font-size: 28rpx;
		color: #333;
		font-weight: 500;
	}

	.bind-btn {
		font-size: 26rpx;
		color: #3a7bd5;
		font-weight: 500;
	}

	.account-tip {
		display: block;
		font-size: 24rpx;
		color: #999;
		margin-top: 12rpx;
		text-align: right;
	}

	/* 操作按钮 */
	.action-buttons {
		position: relative; /* 供提现按钮旁的问号提示定位 */
		display: flex;
		justify-content: space-between;
		margin-top: 40rpx;
		gap: 20rpx;
	}
	
	.button-item {
		flex: 1;
		height: 80rpx;
		line-height: 80rpx;
		border-radius: 40rpx;
		font-size: 32rpx;
		font-weight: 500;
		border: none;
		text-align: center;
	}
	
	.recharge-btn {
		background-color: #f8f8fa;
		color: #333;
	}
	.payouts-btn {
		background-color: #09BB07;
		color: #fff;
	}

	.withdraw-btn {
		background-color: #3a7bd5;
		color: #fff;
	}

	/* 提现按钮旁的明显提醒（问号提示，覆盖在按钮右侧边缘上方） */
	.withdraw-tip-btn {
		position: absolute;
		right: 36rpx;
		top: 0;
		height: 80rpx;
		display: flex;
		align-items: center;
		z-index: 5;
	}

	.withdraw-tip-btn .tip-text {
		font-size: 26rpx;
		color: #fff;
		margin-left: 6rpx;
	}

	.detail-btn {
		background-color: #f0f0f0;
		color: #333;
	}

	.button-item.full-width {
		width: 100%;
		flex: none;
	}
	
	/* 收支明细 */
	.record-section {
		background-color: #fff;
		border-radius: 16rpx;
		padding: 30rpx;
		margin-top: 30rpx;
		box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
	}
	
	.section-header {
		display: flex;
		justify-content: space-between;
		align-items: center;
		margin-bottom: 30rpx;
	}
	
	.section-header .title {
		font-size: 32rpx;
		font-weight: bold;
		color: #333;
	}
	
	.section-header .more {
		font-size: 26rpx;
		color: #999;
	}
	
	.record-list {
		padding: 0 10rpx;
	}
	
	.record-item {
		display: flex;
		justify-content: space-between;
		align-items: center;
		padding: 25rpx 0;
		border-bottom: 1rpx solid #f5f5f5;
	}
	
	.record-left {
		display: flex;
		align-items: center;
	}

	.record-avatar {
		width: 72rpx;
		height: 72rpx;
		border-radius: 50%;
		flex-shrink: 0;
		margin-right: 20rpx;
	}

	.record-info {
		display: flex;
		flex-direction: column;
	}

	.record-desc {
		font-size: 24rpx;
		color: #999;
		margin-bottom: 4rpx;
	}
	
	.record-title {
		font-size: 30rpx;
		color: #333;
		margin-bottom: 8rpx;
	}
	
	.record-time {
		font-size: 24rpx;
		color: #999;
	}
	
	.record-right {
		display: flex;
		flex-direction: column;
		align-items: flex-end;
	}

	.record-amount {
		font-size: 32rpx;
		font-weight: 500;
	}

	.record-status {
		font-size: 24rpx;
		margin-top: 8rpx;
	}

	.record-empty {
		text-align: center;
		padding: 40rpx 0;
		font-size: 26rpx;
		color: #999;
	}

	/* 子tab样式 */
	.sub-tabs {
		display: flex;
		gap: 30rpx;
	}

	.sub-tab {
		font-size: 30rpx;
		color: #999;
		padding-bottom: 8rpx;
		position: relative;
	}

	.sub-tab.active {
		color: #333;
		font-weight: bold;
	}

	.sub-tab.active::after {
		content: '';
		position: absolute;
		bottom: 0;
		left: 50%;
		transform: translateX(-50%);
		width: 40rpx;
		height: 4rpx;
		background-color: #3a7bd5;
		border-radius: 2rpx;
	}

	.reject-reason {
		color: #F56C6C;
	}

	.confirm-tip {
		color: #409EFF !important;
		font-weight: 500;
	}

	.withdraw-record-item {
		flex-wrap: wrap;
	}

	.confirm-btn {
		margin-top: 12rpx;
		padding: 8rpx 24rpx;
		background: linear-gradient(135deg, #3a7bd5, #00d2ff);
		border-radius: 24rpx;
		display: inline-flex;
		align-items: center;
	}

	.confirm-btn text {
		font-size: 22rpx;
		color: #fff;
		font-weight: 500;
	}
</style>
