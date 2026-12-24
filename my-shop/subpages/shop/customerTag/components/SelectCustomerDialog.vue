<template>
	<u-popup v-model="show" mode="bottom" @close="onClose">
		<view style="font-size: 36rpx; text-align: center; padding: 20rpx 0">请选择客户</view>

		<!-- 搜索框 -->
		<view style="padding: 0 30rpx 20rpx">
			<u-search v-model="searchKeyword" placeholder="搜索客户昵称或用户名" @search="loadCustomerList"
				@clear="onSearchClear" @input="onSearchInput"></u-search>
		</view>

		<view style="height: 800rpx; overflow: auto">
			<!-- 加载中状态 -->
			<view v-if="loading" class="loading-container">
				<u-loading mode="circle"></u-loading>
				<text style="margin-top: 20rpx; font-size: 28rpx; color: #999">加载中...</text>
			</view>

			<!-- 客户列表（分组显示） -->
			<view v-else-if="groupedList.length > 0" class="list">
				<view v-for="(group, gIndex) in groupedList" :key="group.key" class="group">
					<view class="group-title">{{ group.key }}</view>
					<view class="item" v-for="(item, index) in group.list" :key="item.id" @click="onClick(item)">
						<image :src="getAvatar(item)" mode="aspectFill" lazy-load webp class="friend-avatar"
							@error="onAvatarError($event, item)" />
						<view class="item-name">{{ item.nickname || item.username || '未设置昵称' }}</view>
						<u-checkbox :value="isChecked(item)" :disabled="isDisabled(item)"></u-checkbox>
					</view>
				</view>
			</view>

			<!-- 空状态 -->
			<view v-else class="empty-container">
				<text class="empty-text">{{ emptyText }}</text>
			</view>
		</view>

		<view class="footer">
			<u-button class="button" shape="circle" @click="cancel">取消</u-button>
			<u-button class="button" shape="circle" type="primary"
				@click="confirm">确定({{ checkedList.length }})</u-button>
		</view>
		<view class="safe-area-inset-bottom"></view>
	</u-popup>
</template>

<script>
	import { uploadUrl } from '@/utils/BaseUrl';

	export default {
		data() {
			return {
				uploadsrc: uploadUrl,
				show: false,
				loading: false,
				dataList: [], // 可选客户列表（粉丝列表）
				resolve: null,
				disabledIds: [], // 已禁用的ID列表（已在标签中的客户）
				checkedList: [], // 已选中的客户列表
				searchKeyword: '', // 搜索关键词
				emptyText: '暂无可选客户',
			};
		},
		computed: {
			checkedIds() {
				return this.checkedList.map((item) => item.id);
			},
			// 按首字母/首字分组，分组键排序：数字 -> A-Z -> 其他
			groupedList() {
				if (!this.dataList || this.dataList.length === 0) return [];
				const map = {};
				this.dataList.forEach((item) => {
					const name = (item.nickname || item.username || '').trim() || '其他';
					let key = name.charAt(0);
					if (/[A-Za-z]/.test(key)) key = key.toUpperCase();
					else if (/[0-9]/.test(key)) key = '0-9';
					else if (!key || key === '') key = '#';
					if (!map[key]) map[key] = { key, list: [] };
					map[key].list.push(item);
				});
				const keys = Object.keys(map).sort((a, b) => {
					if (a === '#') return 1;
					if (b === '#') return -1;
					if (a === '0-9' && b !== '0-9') return -1;
					if (b === '0-9' && a !== '0-9') return 1;
					if (/^[0-9]$/.test(a) && /^[0-9]$/.test(b)) return a.localeCompare(b);
					if (/^[A-Z]$/.test(a) && /^[A-Z]$/.test(b)) return a.localeCompare(b);
					return String(a).localeCompare(b, 'zh');
				});
				return keys.map((k) => map[k]);
			},
		},
		methods: {
			/**
			 * 打开选择对话框
			 * @param {Array} disabledIds 已禁用的客户ID列表
			 */
			open(disabledIds) {
				return new Promise((resolve) => {
					this.resolve = resolve;
					this.show = true;
					this.disabledIds = disabledIds || [];
					this.searchKeyword = '';
					// 加载客户列表
					this.loadCustomerList();
				});
			},

			/**
			 * 加载可选客户列表（粉丝列表）
			 */
			async loadCustomerList() {
				try {
					this.loading = true;
					this.emptyText = '加载中...';

					const res = await this.$get('/customer/tag/available-customers', {
						page: 1,
						size: 100, // 一次加载100个客户
						searchWords: this.searchKeyword || ''
					});

					if (res.code === 200 && res.data) {
						this.dataList = res.data.list || [];
						this.emptyText = this.searchKeyword ? '未找到匹配的客户' : '暂无粉丝，无法添加客户';
					} else {
						this.dataList = [];
						this.emptyText = res.message || '加载失败';
						uni.showToast({
							title: res.message || '加载失败',
							icon: 'none'
						});
					}
				} catch (error) {
					console.error('加载可选客户列表失败:', error);
					this.dataList = [];
					this.emptyText = '加载失败，请重试';
					uni.showToast({
						title: '加载失败，请重试',
						icon: 'none'
					});
				} finally {
					this.loading = false;
				}
			},

			/**
			 * 搜索清空回调（点击清除按钮）
			 */
			onSearchClear() {
				this.searchKeyword = '';
				this.loadCustomerList();
			},

			/**
			 * 搜索输入回调（退格键删空时恢复未搜索状态）
			 */
			onSearchInput(value) {
				if (!value) {
					this.searchKeyword = '';
					this.loadCustomerList();
				}
			},

			/**
			 * 确认选择
			 */
			confirm() {
				const res = this.checkedList;
				this.resolve(res);
				this.show = false;
			},

			/**
			 * 取消选择
			 */
			cancel() {
				this.show = false;
			},

			/**
			 * 关闭回调
			 */
			onClose() {
				this.disabledIds = [];
				this.checkedList = [];
				this.searchKeyword = '';
				this.dataList = [];
			},

			/**
			 * 点击项目
			 */
			onClick(item) {
				if (this.isDisabled(item)) {
					return;
				}
				const findIndex = this.checkedList.findIndex(
					(item2) => item.id == item2.id
				);
				if (findIndex != -1) {
					this.checkedList.splice(findIndex, 1);
				} else {
					this.checkedList.push(item);
				}
			},

			/**
			 * 判断是否禁用
			 */
			isDisabled(item) {
				return this.disabledIds.includes(item.id);
			},

			/**
			 * 判断是否选中
			 */
			isChecked(item) {
				return this.checkedIds.includes(item.id);
			},

			/**
			 * 获取客户头像地址（确保头像能显示）
			 */
			getAvatar(item) {
				if (item._avatarError) return '/static/default-avatar.png';
				if (item.avatarUrl) return item.avatarUrl;
				if (item.avatarName)
					return `${this.uploadsrc}${String(item.avatarName).replace(/\/uploads\//g, '')}`;
				return '/static/default-avatar.png';
			},

			onAvatarError(e, item) {
				item._avatarError = true;
				this.$forceUpdate();
			},
		},
	};
</script>

<style scoped lang="scss">
	.friend-avatar {
		width: 80rpx;
		height: 80rpx;
		border-radius: 50%;
	}

	.loading-container {
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		padding: 200rpx 0;
	}

	.empty-container {
		display: flex;
		align-items: center;
		justify-content: center;
		padding: 200rpx 0;

		.empty-text {
			font-size: 28rpx;
			color: #999;
		}
	}

	.list {
		padding: 0 30rpx;
	}

	.group {
		.group-title {
			font-size: 26rpx;
			color: #999;
			background: #f8f8f8;
			margin: 0 -30rpx;
			padding: 12rpx 30rpx 12rpx 20rpx;
		}

		.item {
			display: flex;
			align-items: center;
			gap: 20rpx;
			padding: 20rpx 0;

			.item-name {
				font-size: 30rpx;
				flex: 1;
			}

			&:not(:first-child) {
				border-top: 1rpx solid #f0f0f0;
			}
		}
	}

	.footer {
		display: flex;
		padding: 20rpx 30rpx;
		gap: 20rpx;
		border-top: 1rpx solid #f0f0f0;

		.button {
			flex: 1;
		}
	}

	.safe-area-inset-bottom {
		height: env(safe-area-inset-bottom);
	}
</style>