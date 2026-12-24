<template>
	<view class="benefit-container">
		<!-- 顶部导航栏 -->
		<view class="nav-bar" :style="{'padding-top':statusBarHeight+'px'}">
			<view class="nav-content">
				<u-icon @click="goBack" style="position: absolute;left:30rpx" name="arrow-left" size="45"></u-icon>
				<view class="nav-title">权益对比</view>
			</view>
		</view>
		<view class="table-row header-row">
			<view class="table-cell first-column">
				<text>权益</text>
			</view>
			<view class="table-cell first-column">
				<text>云相册版</text>
			</view>
			<view class="table-cell first-column">
				<text>商城版</text>
			</view>
			<view class="table-cell first-column">
				<text>企业版</text>
			</view>
		</view>

		<scroll-view class="benefit-table" scroll-x="true" scroll-y="true" :style="{'height': scrollViewHeight + 'px'}">
			<!-- 权益对比表格 -->
			<!-- 账号数量 -->
			<view class="table-row" style="border-top-right-radius:20rpx;border-top-left-radius: 20rpx;">
				<view class="table-cell ">
					<text>发布图文</text>
				</view>
				<view class="table-cell">
				</view>
				<view class="table-cell">
				</view>
				<view class="table-cell">
				</view>
			</view>

			<!-- 存储空间 -->
			<view class="table-row">
				<view class="table-cell ">
					<text>批发转发</text>
				</view>
				<view class="table-cell">
				</view>
				<view class="table-cell">
				</view>
				<view class="table-cell">
				</view>
			</view>

			<!-- 可创建/存储笔记数量 -->
			<view class="table-row">
				<view class="table-cell ">
					<text>店铺装修</text>
				</view>
				<view class="table-cell">
				</view>
				<view class="table-cell">
				</view>
				<view class="table-cell">
				</view>
			</view>

			<!-- 一键写笔记产品数量 -->
			<view class="table-row">
				<view class="table-cell ">
					<text>自己跟图</text>
				</view>
				<view class="table-cell">
				</view>
				<view class="table-cell">
				</view>
				<view class="table-cell">
				</view>
			</view>

			<!-- 微信收藏笔记一键导入转存 -->
			<view class="table-row">
				<view class="table-cell ">
					<text>云空间</text>
				</view>
				<view class="table-cell">
					<text>300G</text>
				</view>
				<view class="table-cell">
					<text>1t</text>
				</view>
				<view class="table-cell">
					<text>无限空间</text>
				</view>
			</view>

			<!-- 保护你的笔记隐私 -->
			<view class="table-row">
				<view class="table-cell ">
					<view>相册网址</view>
				</view>
				<view class="table-cell">
					<u-icon name="close" size="25"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon name="close" size="25"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
			</view>

			<!-- 生成快团/群接龙/群团团/微店/花城链接 -->
			<view class="table-row">
				<view class="table-cell ">
					<text>生成快团/群接龙/群团团/微店/花城链接</text>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
			</view>

			<!-- 产品库专属产品主页 -->
			<view class="table-row">
				<view class="table-cell ">
					<text>产品库专属产品主页</text>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
			</view>

			<!-- 快团团/群接龙笔记一键转存 -->
			<view class="table-row">
				<view class="table-cell">
					<text>快团团/群接龙笔记一键转存</text>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
			</view>

			<!-- 笔记批量分享 -->
			<view class="table-row">
				<view class="table-cell ">
					<text>笔记批量分享</text>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
			</view>

			<!-- 多余笔记合并功能 -->
			<view class="table-row">
				<view class="table-cell ">
					<text>多余笔记合并功能</text>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
			</view>

			<!-- 笔记内容复制保护 -->
			<view class="table-row">
				<view class="table-cell ">
					<text>笔记内容复制保护</text>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
			</view>

			<!-- 复制转存他人笔记 -->
			<view class="table-row">
				<view class="table-cell ">
					<text>复制转存他人笔记</text>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
			</view>

			<!-- 下载笔记素材 -->
			<view class="table-row">
				<view class="table-cell ">
					<text>下载笔记素材</text>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
			</view>

			<!-- 笔记访问数据权限 -->
			<view class="table-row">
				<view class="table-cell ">
					<text>笔记访问数据权限</text>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
				<view class="table-cell">
					<u-icon color="#70aa86" close name="checkmark" size="35"></u-icon>
				</view>
			</view>

		</scroll-view>
		<!-- 固定在右下角的分享按钮 -->
		<view class="share-btn" @click="handleShare">
			<uni-icons type="paperplane-filled" color="#04c158" size="25"></uni-icons>
		</view>
	</view>
</template>

<script>
	export default {
		data() {
			return {
				statusBarHeight: 0,
				navBarHeight: 44, // 默认值
				menuButtonHeight: 32, // 微信小程序胶囊按钮高度
				scrollViewHeight: 0 // 动态计算的高度

			}
		},
		onLoad() {
			this.initNavBar()
			this.calculateScrollHeight();
		},
		onReady() {
			// 确保页面渲染完成后再计算高度
			this.calculateScrollHeight().then(() => {
				console.log('高度计算完成', this.scrollViewHeight);
			});
		},
		methods: {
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
		background-color: #f5f5f5;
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
		background: url(/static/mine/cardbg.png) no-repeat;
		background-size: cover;
		background-position: center;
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
		border-radius: 10rpx;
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
		background-color: #714f22;
		margin: 0 20rpx;
		padding: 0;
		border-top-right-radius: 10rpx;
		border-top-left-radius: 10rpx;
	}

	.table-cell {
		flex: 1;
		padding: 20rpx 10rpx;
		display: flex;
		flex-direction: column;
		justify-content: center;
		align-items: center;
		text-align: center;
	}

	.first-column {
		align-items: flex-start;
		text-align: left;
		color: #fff;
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
</style>