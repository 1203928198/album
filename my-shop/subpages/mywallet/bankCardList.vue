<template>
	<view class="bank-card-container">
		<view v-if="loading && !hasLoaded" class="loading-state">加载中...</view>
		<!-- 银行卡列表 -->
		<view class="card-list">
			<view
				class="card-item"
				v-for="(card, index) in cardList"
				:key="index"
				:style="{background: card.bgColor}"
				@click="selectCard(index)"
			>
				<view class="card-header">
					<image :src="card.bankIcon" class="bank-icon" mode="aspectFit" @error="onBankIconError(card)"></image>
					<text class="bank-name">{{ card.bankName }}</text>
					<text
						class="default-tag"
						v-if="card.isDefault"
					>默认</text>
				</view>
<!--				<view class="card-number">**** **** **** {{ card.lastFourDigits }}</view>-->
				<view class="card-number">{{ card.cardNumber }}</view>
				<view class="card-footer">
					<text class="card-type">{{ card.cardType }}</text>
					<view class="card-actions">
						<text
							class="action-btn delete"
							@click.stop="deleteCard(index)"
						>删除</text>
					</view>
				</view>
			</view>
			
			<!-- 添加银行卡（暂时隐藏，银行卡从进件时同步） -->
			<!-- <view class="add-card" @click="addBankCard">
				<u-icon name="plus" size="36" color="#3a7bd5"></u-icon>
				<text class="add-text">添加银行卡</text>
			</view> -->
		</view>
	</view>
</template>

<script>
	import { readBankCardsPrefetch, loadBankCardsPrefetch, invalidateBankCardsPrefetch } from '@/utils/bankCardPrefetch.js';
	import { resolveBankIcon, DEFAULT_BANK_ICON } from '@/utils/bankIcon.js';
	export default {
		data() {
			return {
				cardList: [],
				loading: false,
				hasLoaded: false
			}
		},
		onShow() {
			// 首次与返回统一从这里加载：先展示预加载结果，再静默核对。
			const cached = readBankCardsPrefetch();
			if (cached) this.applyBankCards(cached);
			this.loadBankCards();
		},
		methods: {
			goBack() {
				const pages = getCurrentPages();
				if (pages.length > 1) {
					uni.navigateBack();
				} else {
					uni.switchTab({ url: '/pages/mine/mine' });
				}
			},

			/**
			 * 加载银行卡列表
			 */
			async loadBankCards() {
				if (this.loading) return;
				this.loading = true;
				try {
					const cards = await loadBankCardsPrefetch((...args) => this.$get(...args));
					this.applyBankCards(cards);
				} catch (error) {
					console.error('加载银行卡列表失败:', error);
					uni.showToast({
						title: '加载失败',
						icon: 'none'
					});
				} finally {
					this.loading = false;
				}
			},

			applyBankCards(cards) {
				const next = cards.map(card => ({
					cardId: card.id,
					bankName: card.bankName,
					bankIcon: resolveBankIcon(card.bankName),
					lastFourDigits: card.cardNumberMasked ? card.cardNumberMasked.slice(-4) : '****',
					cardNumber: card.cardNumberMasked,
					cardType: card.cardType || '储蓄卡',
					isDefault: card.isDefault === true,
					bgColor: this.getBankColor(card.bankName)
				}));
				if (JSON.stringify(next) !== JSON.stringify(this.cardList)) {
					this.cardList = next;
				}
				this.hasLoaded = true;
			},

			onCardsChanged() {
				invalidateBankCardsPrefetch();
			},

			onBankIconError(card) {
				console.warn('银行卡图标加载失败:', card.bankIcon);
				if (card.bankIcon !== DEFAULT_BANK_ICON) this.$set(card, 'bankIcon', DEFAULT_BANK_ICON);
			},

			/**
			 * 根据银行名称获取背景色
			 */
			getBankColor(bankName) {
				const colorMap = {
					'工商银行': 'linear-gradient(135deg, #3a7bd5, #00d2ff)',
					'建设银行': 'linear-gradient(135deg, #f46b45, #eea849)',
					'农业银行': 'linear-gradient(135deg, #43cea2, #185a9d)',
					'中国银行': 'linear-gradient(135deg, #d53369, #daae51)',
					'招商银行': 'linear-gradient(135deg, #667eea, #764ba2)',
					'交通银行': 'linear-gradient(135deg, #f093fb, #f5576c)'
				};
				return colorMap[bankName] || 'linear-gradient(135deg, #3a7bd5, #00d2ff)';
			},

			// 选中银行卡：设为默认并返回
			async selectCard(index) {
				const card = this.cardList[index];

				// 如果已经是默认卡，直接返回
				if (card.isDefault) {
					uni.navigateBack();
					return;
				}

				try {
					uni.showLoading({ title: '设置中...' });
					const res = await this.$put(`/wallet/bankcard/${card.cardId}/default`);

					if (res.code === 200) {
						uni.showToast({
							title: '已选择该银行卡',
							icon: 'success'
						});
						// 延迟返回，让用户看到提示
						setTimeout(() => {
							uni.navigateBack();
						}, 500);
					} else {
						uni.hideLoading();
						uni.showToast({
							title: res.message || '设置失败',
							icon: 'none'
						});
					}
				} catch (error) {
					uni.hideLoading();
					console.error('设置默认银行卡失败:', error);
					uni.showToast({
						title: '设置失败',
						icon: 'none'
					});
				}
			},

			// 设为默认
			async setAsDefault(index) {
				const card = this.cardList[index];

				try {
					const res = await this.$put(`/wallet/bankcard/${card.cardId}/default`);

					if (res.code === 200) {
						// 更新本地数据
						this.cardList.forEach((item, i) => {
							item.isDefault = i === index;
						});

						uni.showToast({
							title: '设置默认成功',
							icon: 'success'
						});
					} else {
						uni.showToast({
							title: res.message || '设置失败',
							icon: 'none'
						});
					}
				} catch (error) {
					console.error('设置默认银行卡失败:', error);
					uni.showToast({
						title: '设置失败',
						icon: 'none'
					});
				}
			},

			// 删除银行卡
			deleteCard(index) {
				const card = this.cardList[index];

				// 不允许删除默认卡
				if (card.isDefault) {
					uni.showToast({
						title: '默认银行卡不能删除',
						icon: 'none'
					});
					return;
				}

				uni.showModal({
					title: '提示',
					content: '确定要删除这张银行卡吗？',
					success: async (res) => {
						if (res.confirm) {
							try {
								const apiRes = await this.$delete(`/wallet/bankcard/${card.cardId}`);

								if (apiRes.code === 200) {
									this.onCardsChanged();
									// 从列表中移除
									this.cardList.splice(index, 1);

									uni.showToast({
										title: '删除成功',
										icon: 'success'
									});
								} else {
									uni.showToast({
										title: apiRes.message || '删除失败',
										icon: 'none'
									});
								}
							} catch (error) {
								console.error('删除银行卡失败:', error);
								uni.showToast({
									title: '删除失败',
									icon: 'none'
								});
							}
						}
					}
				});
			},

			// 添加银行卡
			addBankCard() {
				uni.navigateTo({
					url: '/subpages/mywallet/addBankCard'
				});
			}
		}
	}
</script>

<style scoped>
	.bank-card-container {
		padding: 0 20rpx;
		background-color: #f5f5f5;
		min-height: 100vh;
	}

	/* 银行卡列表 */
	.loading-state {
		padding: 40rpx 0;
		text-align: center;
		color: #999;
		font-size: 28rpx;
	}

	.card-list {
		padding: 30rpx 0;
	}

	.card-item {
		/* height: 220rpx; */
		border-radius: 16rpx;
		padding: 30rpx;
		box-sizing: border-box;
		margin-bottom: 30rpx;
		color: #fff;
		box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.1);
	}

	.card-header {
		display: flex;
		align-items: center;
		margin-bottom: 30rpx;
	}

	.bank-icon {
		width: 50rpx;
		height: 50rpx;
		margin-right: 15rpx;
	}

	.bank-name {
		font-size: 32rpx;
		font-weight: bold;
	}

	.default-tag {
		font-size: 22rpx;
		background-color: rgba(255, 255, 255, 0.3);
		padding: 4rpx 12rpx;
		border-radius: 12rpx;
		margin-left: 15rpx;
	}

	.card-number {
		font-size: 36rpx;
		letter-spacing: 2rpx;
		margin-bottom: 30rpx;
	}

	.card-footer {
		display: flex;
		justify-content: space-between;
		align-items: center;
	}

	.card-type {
		font-size: 26rpx;
	}

	.card-actions {
		display: flex;
	}

	.action-btn {
		font-size: 26rpx;
		padding: 6rpx 15rpx;
		background-color: rgba(255, 255, 255, 0.3);
		border-radius: 20rpx;
		margin-left: 15rpx;
	}

	.action-btn.delete {
		background-color: rgba(255, 255, 255, 0.15);
	}

	/* 添加银行卡 */
	.add-card {
		height: 120rpx;
		background-color: #fff;
		border-radius: 16rpx;
		display: flex;
		justify-content: center;
		align-items: center;
		color: #3a7bd5;
		font-size: 30rpx;
		box-shadow: 0 4rpx 12rpx rgba(0, 0, 0, 0.05);
	}

	.add-text {
		margin-left: 15rpx;
	}
</style>
