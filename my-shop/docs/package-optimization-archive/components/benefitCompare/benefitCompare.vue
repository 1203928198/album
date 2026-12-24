<template>
	<view class="benefit-container">
		<!-- 顶部导航栏 -->
		<!-- <view class="nav-bar" :style="{'padding-top':statusBarHeight+'px'}">
			<view class="nav-content">
				<u-icon @click="goBack" style="position: absolute;left:30rpx" name="arrow-left" size="45"></u-icon>
				<view class="nav-title">权益对比</view>
			</view>
		</view> -->
		<!-- <view style="color: #71400E;padding-left:30rpx;font-size: 1.1rem;">会员权益</view> -->
		<view v-if="effectiveLoading && !hasData" class="table-row header-row">
			<view class="table-cell benefit-title-cell">
				<view class="benefit-skeleton benefit-skeleton--title"></view>
			</view>
			<view class="table-cell package-name-cell" v-for="n in 3" :key="'header-' + n">
				<view class="benefit-skeleton benefit-skeleton--package"></view>
			</view>
		</view>
		<view v-else class="table-row header-row">
			<view class="table-cell benefit-title-cell">
				<text class="benefit-title-text">会员权益</text>
			</view>
			<view class="table-cell package-name-cell" v-for="(pkg, index) in effectivePackages" :key="index">
				<text class="package-name-text">{{ pkg.packageName }}</text>
			</view>
		</view>

		<scroll-view class="benefit-table" scroll-x="true" scroll-y="true">
			<template v-if="effectiveLoading && !hasData">
				<view class="table-row" v-for="n in 6" :key="'skeleton-' + n">
					<view class="table-cell benefit-name-cell">
						<view class="benefit-skeleton benefit-skeleton--benefit"></view>
					</view>
					<view class="table-cell" v-for="m in 3" :key="'cell-' + n + '-' + m">
						<view class="benefit-skeleton benefit-skeleton--cell"></view>
					</view>
				</view>
			</template>
			<template v-else>
				<!-- 权益对比表格 - 动态渲染 -->
				<view class="table-row" v-for="(benefit, bIndex) in effectiveAllBenefits" :key="bIndex">
					<view class="table-cell benefit-name-cell">
						<text class="benefit-name-text">{{ benefit.benefitName }}</text>
					</view>
					<view class="table-cell" v-for="(pkg, pIndex) in effectivePackages" :key="pIndex">
						<!-- 根据权益值显示不同内容 -->
						<template v-if="getBenefitValue(pkg, benefit.benefitId)">
							<!-- 有具体值则显示值 -->
							<text v-if="getBenefitValue(pkg, benefit.benefitId) !== 'true'">
								{{ getBenefitValue(pkg, benefit.benefitId) }}
							</text>
							<!-- 值为true则显示勾选图标 -->
							<u-icon v-else color="#1e8cee" name="checkmark" size="40"></u-icon>
						</template>
						<!-- 不包含该权益则显示叉号 -->
						<u-icon v-else name="close" size="25" color="#C6D4E1"></u-icon>
					</view>
				</view>
			</template>
		</scroll-view>

		<!-- 固定在右下角的分享按钮（已注释）
		<view class="share-btn" @click="handleShare">
			<uni-icons type="paperplane-filled" color="#04c158" size="25"></uni-icons>
		</view>
		-->
	</view>
</template>

<script>
/**
 * 会员权益对比组件
 * 从后端API获取权益对比数据并动态渲染
 * @author BlackJack
 * @date 2026-01-12
 */
	export default {
		props: {
			allBenefitsData: {
				type: Array,
				default: () => []
			},
			packagesData: {
				type: Array,
				default: () => []
			},
			loadingData: {
				type: Boolean,
				default: false
			}
		},
		data() {
			return {
				statusBarHeight: 0,
				navBarHeight: 44, // 默认值
				menuButtonHeight: 32, // 微信小程序胶囊按钮高度
				scrollViewHeight: 0, // 动态计算的高度
				allBenefits: [],
				packages: [],
				loading: true
			}
		},
		computed: {
			effectiveAllBenefits() {
				return this.allBenefitsData && this.allBenefitsData.length ? this.allBenefitsData : this.allBenefits
			},
			effectivePackages() {
				return this.packagesData && this.packagesData.length ? this.packagesData : this.packages
			},
			effectiveLoading() {
				return this.loadingData || this.loading
			},
			hasData() {
				return Array.isArray(this.effectiveAllBenefits) && this.effectiveAllBenefits.length > 0 &&
					Array.isArray(this.effectivePackages) && this.effectivePackages.length > 0
			}
		},
		mounted() {
			this.initNavBar()
			this.calculateScrollHeight();
			if (!this.allBenefitsData.length || !this.packagesData.length) {
				this.loadCompareData();
			} else {
				this.loading = false;
			}
		},
		methods: {
			/**
			 * 加载权益对比数据
			 * @author BlackJack
			 * @date 2026-01-12
			 */
			async loadCompareData() {
				this.loading = true;
				try {
					const res = await this.$get('/membership/packages/compare', {}, {
						showLoading: false
					});
					
					console.log('[权益对比] 数据返回:', res);
					
					if (res && res.code === 200 && res.data) {
						this.allBenefits = res.data.allBenefits || [];
						this.packages = res.data.packages || [];
						console.log('[权益对比] 权益列表:', this.allBenefits);
						console.log('[权益对比] 套餐列表:', this.packages);
					} else {
						console.warn('[权益对比] 没有返回有效数据，使用默认数据');
						this.useDefaultData();
					}
				} catch (error) {
					console.error('[权益对比] 加载数据失败:', error);
					this.useDefaultData();
				} finally {
					this.loading = false;
				}
			},
			
			/**
			 * 使用默认数据（备用方案）
			 * @author BlackJack
			 * @date 2026-01-12
			 */
			useDefaultData() {
				this.allBenefits = [
					{ benefitId: 1, benefitName: '云空间' },
					{ benefitId: 2, benefitName: '相册网址' },
					{ benefitId: 3, benefitName: '生成快团/群接龙/群团团/微店/花城链接' },
					{ benefitId: 4, benefitName: '产品库专属产品主页' },
					{ benefitId: 5, benefitName: '快团团/群接龙笔记一键转存' },
					{ benefitId: 6, benefitName: '笔记批量分享' }
				];
				this.packages = [
					{
						packageId: 1,
						packageName: '云相册版',
						benefits: [
							{ benefitId: 1, included: true, benefitValue: '300G' },
							{ benefitId: 2, included: false, benefitValue: null },
							{ benefitId: 3, included: true, benefitValue: 'true' },
							{ benefitId: 4, included: true, benefitValue: 'true' },
							{ benefitId: 5, included: true, benefitValue: 'true' },
							{ benefitId: 6, included: true, benefitValue: 'true' }
						]
					},
					{
						packageId: 2,
						packageName: '商城版',
						benefits: [
							{ benefitId: 1, included: true, benefitValue: '1T' },
							{ benefitId: 2, included: false, benefitValue: null },
							{ benefitId: 3, included: true, benefitValue: 'true' },
							{ benefitId: 4, included: true, benefitValue: 'true' },
							{ benefitId: 5, included: true, benefitValue: 'true' },
							{ benefitId: 6, included: true, benefitValue: 'true' }
						]
					},
					{
						packageId: 3,
						packageName: '企业版',
						benefits: [
							{ benefitId: 1, included: true, benefitValue: '无限空间' },
							{ benefitId: 2, included: true, benefitValue: 'true' },
							{ benefitId: 3, included: true, benefitValue: 'true' },
							{ benefitId: 4, included: true, benefitValue: 'true' },
							{ benefitId: 5, included: true, benefitValue: 'true' },
							{ benefitId: 6, included: true, benefitValue: 'true' }
						]
					}
				];
			},
			
			/**
			 * 获取套餐的权益值
			 * @author BlackJack
			 * @date 2026-01-12
			 */
			getBenefitValue(pkg, benefitId) {
				if (!pkg || !pkg.benefits) {
					return null;
				}
				const benefit = pkg.benefits.find(b => b.benefitId === benefitId);
				if (benefit && benefit.included) {
					return benefit.benefitValue || 'true';
				}
				return null;
			},
			
			// 新增分享方法
			handleShare() {
				uni.share({
					provider: "weixin",
					scene: "WXSceneSession", // 分享到聊天界面
					type: 0,
					title: "VIP会员权益对比",
					summary: "查看不同VIP会员等级的权益对比",
					success: (res) => {
						console.log("分享成功:", res);
					},
					fail: (err) => {
						console.log("分享失败:", err);
					}
				});
			},
			goBack() {
				uni.navigateBack()
			},
			initNavBar() {
				const systemInfo = uni.getSystemInfoSync()
				this.statusBarHeight = systemInfo.statusBarHeight || 0

				// #ifdef MP-WEIXIN
				const menuButtonInfo = uni.getMenuButtonBoundingClientRect()
				this.navBarHeight = (menuButtonInfo.top - this.statusBarHeight) * 2 + menuButtonInfo.height
				this.menuButtonHeight = menuButtonInfo.height
				// #endif

				// #ifdef MP-ALIPAY
				this.navBarHeight = 44
				// #endif

				// #ifdef MP-TOUTIAO
				this.navBarHeight = 48
				// #endif

				// #ifdef MP-BAIDU
				this.navBarHeight = 48
				// #endif

				// 设置CSS变量
				uni.$emit('updateHeaderHeight', this.navBarHeight + this.statusBarHeight)
			},
			calculateScrollHeight() {
				const systemInfo = uni.getSystemInfoSync();

				return new Promise((resolve) => {
					// #ifdef H5
					this.$nextTick(() => {
						try {
							const navBar = document.querySelector('.nav-bar');
							const headerRow = document.querySelector('.header-row');
							const navBarHeight = navBar?.offsetHeight || 0;
							const headerHeight = headerRow?.offsetHeight || 0;
							this.scrollViewHeight = systemInfo.windowHeight - navBarHeight - headerHeight;
						} catch (e) {
							console.warn('H5高度计算失败，使用备用方案', e);
							this.scrollViewHeight = systemInfo.windowHeight * 0.8; // 备用方案
						}
						resolve();
					});
					// #endif

					// #ifndef H5
					const query = uni.createSelectorQuery().in(this);
					query.select('.nav-bar').boundingClientRect(data => {
						const navBarHeight = data?.height || 0;
						query.select('.header-row').boundingClientRect(data => {
							const headerHeight = data?.height || 0;
							this.scrollViewHeight = systemInfo.windowHeight - navBarHeight -
								headerHeight;
							resolve();
						}).exec();
					}).exec();
					// #endif
				});
			}
		}
	}
</script>

<style>
	/* 全局样式 */
	page {
		background-color: #fff;
		font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Oxygen, Ubuntu, Cantarell, 'Open Sans', 'Helvetica Neue', sans-serif;
	}

	/* 导航栏样式 */
	.nav-bar {}

	.nav-content {
		display: flex;
		justify-content: center;
		align-items: center;
		padding: 30rpx;
		position: relative;
	}

	.nav-title {
		font-size: 36rpx;
		font-weight: bold;
	}

	/* 权益对比容器 */
	.benefit-container {
		width: 100%;
		position: relative;
	}

	/* 标题样式 */
	.benefit-header {
		margin-bottom: 30rpx;
		text-align: center;
	}

	.benefit-title {
		font-size: 36rpx;
		font-weight: bold;
		color: #333;
	}

	/* 表格样式 */
	.benefit-table {
		width: 100%;
		/* background-color: #fff; */
		min-height: 540rpx;
	}

	.table-row {
		display: flex;
		border-bottom: 1rpx solid #f0f0f0;
		background-color: #fff;
		padding: 0 20rpx;
	}

	.table-row:last-child {
		border-bottom: none;
	}

	.header-row {
		font-weight: bold;
		/* background-color: #f0f4f7; */
		padding: 0 20rpx;
		border-radius: 20rpx 20rpx 0 0;
	}

	.table-cell {
		flex: 1;
		padding: 20rpx 8rpx;
		display: flex;
		flex-direction: column;
		justify-content: center;
		align-items: center;
		text-align: center;
		min-width: 0;
	}

	.benefit-skeleton {
		position: relative;
		overflow: hidden;
		border-radius: 999rpx;
		background: #eef1f6;
	}

	.benefit-skeleton::after {
		content: "";
		position: absolute;
		top: 0;
		left: -150%;
		width: 120%;
		height: 100%;
		background: linear-gradient(90deg, rgba(255, 255, 255, 0), rgba(255, 255, 255, 0.72), rgba(255, 255, 255, 0));
		animation: benefit-skeleton-shimmer 1.4s ease-in-out infinite;
	}

	/* 会员权益标题单元格 */
	.benefit-title-cell {
		flex: none;
		width: 160rpx;
		min-width: 160rpx;
		padding: 20rpx 12rpx;
	}

	.benefit-title-text {
		color: #f7b144;
		font-size: 30rpx;
		font-weight: bold;
		white-space: nowrap;
	}

	.benefit-skeleton--title {
		width: 120rpx;
		height: 34rpx;
	}

	/* 套餐名称单元格 */
	.package-name-cell {
		flex: 1;
		padding: 20rpx 6rpx;
		min-width: 0;
	}

	.package-name-text {
		font-size: 24rpx;
		font-weight: bold;
		color: #333;
		line-height: 1.3;
		word-break: break-all;
	}

	.benefit-skeleton--package {
		width: 110rpx;
		height: 34rpx;
	}

	/* 权益名称单元格 */
	.benefit-name-cell {
		flex: none;
		width: 160rpx;
		min-width: 160rpx;
		padding: 20rpx 12rpx;
	}

	.benefit-name-text {
		font-size: 24rpx;
		color: #666;
		line-height: 1.3;
		word-break: break-all;
	}

	.benefit-skeleton--benefit {
		width: 120rpx;
		height: 28rpx;
	}

	.benefit-skeleton--cell {
		width: 50rpx;
		height: 28rpx;
	}

	.first-column {
		text-align: center;
		color: #333;
	}

	/* 新增分享按钮样式 */
	.share-btn {
		position: fixed;
		right: 0rpx;
		bottom: 120rpx;
		/* 留出底部安全区域 */
		background-color: #fff;
		border-top-left-radius: 50rpx;
		border-bottom-left-radius: 50rpx;
		padding: 16rpx 24rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		box-shadow: 0 4rpx 12rpx rgba(250, 70, 47, 0.1);
		z-index: 999;
	}

	.share-text {
		color: #fff;
		font-size: 28rpx;
		margin-left: 8rpx;
	}

	/* 适配全面屏底部安全区域 */
	.safe-area-inset-bottom {
		height: env(safe-area-inset-bottom);
		height: constant(safe-area-inset-bottom);
	}
	.bgGreen{
		background-color: rgba(156,221,186,0.5);
	}

	@keyframes benefit-skeleton-shimmer {
		0% {
			left: -150%;
		}
		100% {
			left: 150%;
		}
	}
</style>
