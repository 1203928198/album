<template>
	<view class="priceControlContainer">
		<view class="content">
			<view class="card-section">
				<view class="new-form-item" v-for="item in list" :key="item.key" @click="openViewer(item)">
					<view class="body">
						<view class="label">{{ item.title }}</view>
						<view class="flex-1"></view>
						<view class="action-text link-text">设置</view>
					</view>
					<view class="footer">{{ statusText(item) }}</view>
				</view>
			</view>
		</view>
	</view>
</template>

<script>
	import {
		loadPriceVisibility,
		fetchPriceVisibility,
		savePriceField,
		PRICE_ITEM_PRODUCT_FIELD
	} from '@/utils/priceVisibility.js'

	// 与商品发布页 subpages/shop/addProduct 的 priceViewType 保持一致
	const PRICE_VIEW_TYPE = {
		'1': '公开（所有人可见）',
		'2': '私密（仅自己可见）',
		'3': '部分可见（指定用户）',
		'4': '不给谁看（指定用户不可见）'
	}

	export default {
		data() {
			return {
				settings: loadPriceVisibility(),
				customerTagMap: {},
				list: [{
						key: 'price',
						title: '售价'
					},
					{
						key: 'take',
						title: '拿货价'
					},
					{
						key: 'wholesale',
						title: '批发价'
					},
					{
						key: 'myPackage',
						title: '打包价'
					},
					{
						key: 'offer',
						title: '代发价'
					}
				]
			};
		},
		onLoad() {
			this.loadTagList();
			this.refreshSettings();
			// 登录后以服务端配置为准，换设备/换端保持一致
			fetchPriceVisibility().then((settings) => {
				this.settings = settings;
			});
		},
		onShow() {
			this.refreshSettings();
		},
		methods: {
			refreshSettings() {
				this.settings = loadPriceVisibility();
			},
			// 标签 id 转名称，与商品发布页 footer 的展示一致
			async loadTagList() {
				try {
					const res = await this.$get('/customer/tag/list', {}, {
						showLoading: false
					});
					if (res && (res.code === 200 || res.success)) {
						const map = {};
						(res.data || []).forEach(item => {
							if (!item || item.id === null || item.id === undefined) return;
							map[String(item.id)] = item.name || String(item.id);
						});
						this.customerTagMap = map;
					}
				} catch (e) {}
			},
			formatTagNames(ids) {
				if (!Array.isArray(ids) || ids.length === 0) return '';
				return ids.map(id => this.customerTagMap[String(id)] || id).join('、');
			},
			statusText(item) {
				const config = this.settings[item.key] || {};
				const type = String(config.type || '1');
				const label = PRICE_VIEW_TYPE[type] || PRICE_VIEW_TYPE['1'];
				const names = this.formatTagNames(config.users);
				// 私密价格在商品发布页不展示输入框，这里直接说明，避免用户到发布页找不到而以为配置丢了
				const suffix = type === '2' && item.key !== 'price' ? ' · 发布页不展示' : '';
				return names ? `${label}：${names}${suffix}` : `${label}${suffix}`;
			},
			// 复用商品发布页「谁能看」页面配置可见性
			openViewer(item) {
				const config = this.settings[item.key] || {};
				const type = String(config.type || '1');
				const selected = Array.isArray(config.users) ? config.users.join(',') : '';
				const url = `/subpages/shop/setViewer/index?field=${PRICE_ITEM_PRODUCT_FIELD[item.key]}&type=${type}&selected=${encodeURIComponent(selected)}`;
				console.log('[priceControl] 打开谁能看', item.key, url);
				uni.navigateTo({
					url,
					events: {
						getRes: (data) => {
							this.persist(item.key, {
								type: String(data.type),
								users: Array.isArray(data.users) ? data.users : []
							});
						}
					},
					// 跳转失败时给出提示，避免"点了没反应"无法定位
					fail: (err) => {
						console.error('[priceControl] 跳转失败', err);
						uni.showToast({
							title: `打开失败：${(err && err.errMsg) || '未知错误'}`,
							icon: 'none',
							duration: 3000
						});
					}
				});
			},
			async persist(key, patch) {
				uni.showLoading({
					title: '保存中'
				});
				const saved = await savePriceField(key, patch);
				uni.hideLoading();
				this.refreshSettings();
				uni.showToast({
					title: saved ? '已保存' : '保存失败，请重试',
					icon: 'none'
				});
			}
		}
	};
</script>

<style lang="scss" scoped>
	.priceControlContainer {
		display: flex;
		flex-direction: column;
		align-items: center;
		width: 100%;
		height: 100vh;

		.content {
			flex: 1;
			min-height: 0;
			background-color: #f5f9fa;
			width: 100%;
			display: flex;
			flex-direction: column;
		}
	}

	/* 以下样式与商品发布页 .card-section / .new-form-item 保持一致 */
	.card-section {
		background-color: #fff;
		padding: 16rpx 32rpx;
	}

	.new-form-item {
		border-bottom: 1rpx solid #f0f0f0;
		padding: 6px 0;

		> .body {
			display: flex;
			align-items: center;
			font-size: 26rpx;
			gap: 12rpx;
			min-height: 80rpx;

			.label {
				width: 156rpx;
				flex-shrink: 0;
				color: #1A1A1A;
				font-size: 28rpx;
			}

			.flex-1 {
				flex: 1;
			}

			.action-text {
				white-space: nowrap;
				flex-shrink: 0;
			}

			.link-text {
				color: #2979ff;
			}
		}

		> .footer {
			margin-top: 8rpx;
			color: #999;
			font-size: 22rpx;
			display: flex;
			justify-content: space-between;
		}
	}
</style>
