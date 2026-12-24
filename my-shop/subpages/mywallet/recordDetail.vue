<template>
	<view class="detail-container">
		
		<!-- 主要内容 -->
		<view class="main-content">
			<!-- 金额展示 -->
			<view class="amount-section">
				<text class="amount-label">金额</text>
				<text class="amount-value" :style="{color: recordDetail.amountColor}">{{ recordDetail.amount }}</text>
			</view>
			
			<!-- 详细信息卡片 -->
			<view class="info-card">
				<view class="info-item">
					<text class="info-label">交易类型</text>
					<text class="info-value">{{ recordDetail.title }}</text>
				</view>
				<view class="info-item" v-if="recordDetail.orderNo">
					<text class="info-label">订单编号</text>
					<text class="info-value">{{ recordDetail.orderNo }}</text>
				</view>
				<view class="info-item" v-if="(recordType === 'transaction' || recordType === 'fee') && recordDetail.transactionNo">
					<text class="info-label">交易流水号</text>
					<text class="info-value">{{ recordDetail.transactionNo }}</text>
				</view>
				<view class="info-item" v-if="recordType === 'withdraw'">
					<text class="info-label">提现单号</text>
					<text class="info-value">{{ recordDetail.withdrawNo }}</text>
				</view>
				<view class="info-item" v-if="recordType === 'withdraw'">
					<text class="info-label">到账银行卡</text>
					<text class="info-value">{{ recordDetail.bankCardInfo }}</text>
				</view>
				<view class="info-item">
					<text class="info-label">{{ recordType === 'withdraw' ? '申请时间' : '交易时间' }}</text>
					<text class="info-value">{{ recordDetail.createTime }}</text>
				</view>
				<view class="info-item" v-if="recordDetail.completeTime">
					<text class="info-label">完成时间</text>
					<text class="info-value">{{ recordDetail.completeTime }}</text>
				</view>
				<!-- <view class="info-item">
					<text class="info-label">手续费</text>
					<text class="info-value">¥{{ recordDetail.fee }}</text>
				</view> -->
				<view class="info-item" v-if="recordType === 'withdraw'">
					<text class="info-label">实际到账</text>
					<text class="info-value">¥{{ recordDetail.actualAmount }}</text>
				</view>
				<view class="info-item">
					<text class="info-label">状态</text>
					<text class="info-value" :style="{color: recordDetail.statusColor}">{{ recordDetail.statusText }}</text>
				</view>
				<view class="info-item" v-if="recordDetail.auditRemark">
					<text class="info-label">{{ recordType === 'fee' ? '说明' : '备注' }}</text>
					<text class="info-value">{{ recordDetail.auditRemark }}</text>
				</view>
			</view>
			
			<!-- 底部操作按钮 -->
			<view class="action-buttons" v-if="recordDetail.type === 'expense' && recordType !== 'fee'">
				<button class="action-btn complain-btn">投诉</button>
				<button class="action-btn contact-btn">联系客服</button>
			</view>
		</view>
	</view>
</template>

<script>
	export default {
		data() {
			return {
				id: '',
				recordType: 'withdraw',
				recordDetail: {}
			}
		},
		onLoad(options) {
			this.id = options.id || '';
			this.recordType = options.recordType === 'transaction' || options.recordType === 'fee'
				? options.recordType : 'withdraw';
			this.loadDetail();
		},
		methods: {

			async loadDetail() {
				// 获取提现记录详情
				if (!this.id) {
					uni.showToast({ title: '记录ID不存在', icon: 'none' })
					return
				}

				try {
					uni.showLoading({ title: '加载中...' })

					// 按记录来源读取详情
					const endpoint = this.recordType === 'fee'
						? `/wallet/transactions/fee/detail/${this.id}`
						: this.recordType === 'transaction'
							? `/wallet/transactions/detail/${this.id}` : `/wallet/withdraw/detail/id/${this.id}`;
					const res = await this.$get(endpoint)

					if (res.code === 200 && res.data) {
						const data = res.data
						if (this.recordType === 'transaction' || this.recordType === 'fee') {
							this.recordDetail = {
								...data, createTime: data.createTime || data.time || '',
								type: data.transactionType === 1 ? 'income' : 'expense',
								auditRemark: data.remark || data.description || ''
							};
							return;
						}

						// 格式化数据
						this.recordDetail = {
							id: data.id,
							title: '提现到银行卡',
							createTime: data.createTime || '',
							completeTime: data.completeTime || '',
							amount: '-' + data.amount,
							amountColor: '#f56c6c',
							type: 'expense',
							status: data.status,
							statusText: data.statusText,
							statusColor: data.statusColor,
							withdrawNo: data.withdrawNo || '',
							bankCardInfo: data.bankCardInfo || '',
							fee: data.fee || '0.00',
							actualAmount: data.actualAmount || '',
							auditRemark: data.auditRemark || ''
						}
					} else {
						uni.showToast({ title: res.message || '获取详情失败', icon: 'none' })
					}
				} catch (err) {
					console.error('获取提现详情失败:', err)
					uni.showToast({ title: '网络错误，请稍后重试', icon: 'none' })
				} finally {
					uni.hideLoading()
				}
			},

			// 格式化金额（带正负号）
			formatAmount(amount, type) {
				const prefix = type === 1 ? '+' : '-'
				return prefix + parseFloat(amount).toFixed(2)
			},

			// 格式化月份
			formatMonth(dateTime) {
				if (!dateTime) return ''
				const date = new Date(dateTime)
				return `${date.getFullYear()}年${date.getMonth() + 1}月`
			},

			// 获取交易类型标题
			getTransactionTitle(businessType, transactionType) {
				// businessType: 1-订单收入 2-提现 3-充值 4-退款 5-佣金 6-服务费等
				const titles = {
					1: transactionType === 1 ? '订单收入' : '订单退款',
					2: '提现',
					3: '充值',
					4: '退款',
					5: '佣金收入',
					6: '服务费扣除',
					7: '平台补贴',
					8: '违规罚款'
				}
				return titles[businessType] || '其他'
			},

			// 获取类型图标
			getTypeIcon(businessType) {
				const icons = {
					1: 'shopping-cart',
					2: 'rmb',
					3: 'plus-circle',
					4: 'arrow-left-circle',
					5: 'red-packet',
					6: 'minus-circle',
					7: 'gift',
					8: 'warning'
				}
				return icons[businessType] || 'info-circle'
			},

			// 获取类型颜色
			getTypeColor(businessType) {
				const colors = {
					1: '#3a7bd5',
					2: '#09BB07',
					3: '#FF6A00',
					4: '#f56c6c',
					5: '#FF6A00',
					6: '#f56c6c',
					7: '#67c23a',
					8: '#f56c6c'
				}
				return colors[businessType] || '#999'
			}
		}
	}
</script>

<style scoped>
	.detail-container {
		background-color: #f5f5f5;
		min-height: calc(100vh - var(--window-top, 0px));
	}


	/* 主要内容 */
	.main-content {
		padding: 40rpx 30rpx;
	}
	
	/* 金额区域 */
	.amount-section {
		background-color: #fff;
		border-radius: 16rpx;
		padding: 50rpx 30rpx;
		margin-bottom: 30rpx;
		text-align: center;
		box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
	}
	
	.amount-label {
		display: block;
		font-size: 28rpx;
		color: #999;
		margin-bottom: 20rpx;
	}
	
	.amount-value {
		font-size: 60rpx;
		font-weight: bold;
	}
	
	/* 信息卡片 */
	.info-card {
		background-color: #fff;
		border-radius: 16rpx;
		padding: 0 30rpx;
		box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
	}
	
	.info-item {
		display: flex;
		justify-content: space-between;
		padding: 30rpx 0;
		border-bottom: 1rpx solid #f5f5f5;
	}
	
	.info-item:last-child {
		border-bottom: none;
	}
	
	.info-label {
		font-size: 28rpx;
		color: #999;
	}
	
	.info-value {
		font-size: 28rpx;
		color: #333;
		max-width: 60%;
		text-align: right;
	}
	
	.status-success {
		color: #09BB07;
	}
	
	/* 操作按钮 */
	.action-buttons {
		display: flex;
		justify-content: space-between;
		margin-top: 60rpx;
	}
	
	.action-btn {
		flex: 1;
		height: 90rpx;
		line-height: 90rpx;
		border-radius: 45rpx;
		font-size: 32rpx;
		margin: 0 15rpx;
	}
	
	.complain-btn {
		background-color: #fff;
		color: #3a7bd5;
		border: 1rpx solid #3a7bd5;
	}
	
	.contact-btn {
		background-color: #3a7bd5;
		color: #fff;
	}
</style>
