<template>
	<view class="page-container">
		<view class="page-body" style="padding: 0 30rpx">
			<u-form :model="form" ref="form" label-width="180rpx">
				<u-form-item label="标签名称" required>
					<u-input v-model="form.name" placeholder="请输入标签名称" />
				</u-form-item>
				<u-form-item label="标签成员">
					<view style="width: 100%">
						<u-button type="primary" plain size="mini" @click="handleAddCustomer">添加成员 +</u-button>
						<view class="second-list" v-if="form.secondList.length > 0">
							<view class="second-item" v-for="(item, index) in form.secondList" :key="item.id">
								<view class="" style="display: flex;align-items: center;">
									<image :src="getAvatarSrc(item)" mode="aspectFill" lazy-load webp class="friend-avatar"
										@error="onAvatarError($event, item)" />
									<view style="font-size: 30rpx; flex: 1">
										{{ item.nickname || item.username }}
									</view>
									<!-- <text v-if="item.username"
										style="font-size: 24rpx; color: #999; margin-left: 10rpx">
										(@{{ item.username }})
									</text> -->
								</view>

								<view style="
                    font-size: 24rpx;
                    display: flex;
                    align-items: center;
                    gap: 16rpx;
                  ">
									<view style="color: #e33c2f" @click="form.secondList.splice(index, 1)">删除</view>
								</view>
							</view>
						</view>
						<view v-else class="empty-tip">暂无成员，请点击上方按钮添加</view>
					</view>
				</u-form-item>
			</u-form>
		</view>
		<view class="page-footer">
			<u-button type="primary" shape="circle" :loading="submitting" :disabled="submitting" @click="submit">提交</u-button>
			<view class="safe-area-inset-bottom"></view>
		</view>

		<SelectCustomerDialog ref="selectCustomerDialog"></SelectCustomerDialog>
	</view>
</template>

<script>
	import SelectCustomerDialog from "./components/SelectCustomerDialog.vue";
	import { uploadUrl } from '@/utils/BaseUrl';

	export default {
		components: {
			SelectCustomerDialog
		},
		data() {
			return {
				uploadsrc: uploadUrl,
				tagId: null, // 标签ID（编辑时使用）
				submitting: false,
				form: {
					name: "",
					secondList: [], // 已选择的客户列表
				},
			};
		},
		onLoad(query) {
			if (query.id) {
				// 编辑模式
				this.tagId = query.id;
				uni.setNavigationBarTitle({
					title: "修改客户标签"
				});
				this.loadTagDetail();
			} else {
				// 新增模式
				uni.setNavigationBarTitle({
					title: "新增客户标签"
				});
			}
		},
		methods: {
			/**
			 * 加载标签详情（编辑模式）
			 */
			async loadTagDetail() {
				try {
					uni.showLoading({
						title: '加载中...',
						mask: true
					});
					const res = await this.$get(`/customer/tag/detail/${this.tagId}`);

					if (res.code === 200 && res.data) {
						this.form.name = res.data.name || "";
						this.form.secondList = res.data.children || [];
					} else {
						uni.showToast({
							title: res.message || '加载失败',
							icon: 'none'
						});
						// 加载失败后返回上一页
						setTimeout(() => {
							uni.navigateBack();
						}, 1500);
					}
				} catch (error) {
					console.error('加载标签详情失败:', error);
					uni.showToast({
						title: '加载失败，请重试',
						icon: 'none'
					});
					setTimeout(() => {
						uni.navigateBack();
					}, 1500);
				} finally {
					uni.hideLoading();
				}
			},

			/**
			 * 提交表单
			 */
			async submit() {
				if (this.submitting) return;

				// 验证表单
				if (!this.form.name || !this.form.name.trim()) {
					uni.showToast({
						title: '请输入标签名称',
						icon: 'none'
					});
					return;
				}

				if (this.form.secondList.length === 0) {
					uni.showToast({
						title: '请至少添加一个成员',
						icon: 'none'
					});
					return;
				}

				this.submitting = true;
				let submitSucceeded = false;
				try {
					uni.showLoading({
						title: '提交中...',
						mask: true
					});

					// 构建请求参数
					const params = {
						name: this.form.name.trim(),
						customerIds: this.form.secondList.map(item => item.id)
					};

					let res;
					if (this.tagId) {
						// 更新标签
						res = await this.$post(`/customer/tag/update/${this.tagId}`, params);
					} else {
						// 创建标签
						res = await this.$post('/customer/tag/create', params);
					}

					if (res.code === 200) {
						submitSucceeded = true;
						uni.showToast({
							title: this.tagId ? '修改成功' : '创建成功',
							icon: 'success'
						});
						uni.navigateBack();
					} else {
						uni.showToast({
							title: res.message || '操作失败',
							icon: 'none'
						});
					}
				} catch (error) {
					console.error('提交失败:', error);
					uni.showToast({
						title: '提交失败，请重试',
						icon: 'none'
					});
				} finally {
					uni.hideLoading();
					if (!submitSucceeded) this.submitting = false;
				}
			},

			/**
			 * 添加客户
			 */
			async handleAddCustomer() {
				try {
					const disabledIds = this.form.secondList.map((item) => item.id);
					const resList = await this.$refs.selectCustomerDialog.open(disabledIds);
					if (resList && resList.length > 0) {
						this.form.secondList.push(...resList);
					}
				} catch (error) {
					console.error('添加客户失败:', error);
				}
			},

			getAvatarSrc(item) {
				if (item._avatarError) return '/static/default-avatar.png';
				if (item.avatarUrl) return item.avatarUrl;
				if (item.avatarName) return `${this.uploadsrc}${item.avatarName.replace(/\/uploads\//g, '')}`;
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

	.page-container {
		height: 100vh;
		display: flex;
		flex-direction: column;
		background-color: #fff;

		.page-header {
			padding: 0 30rpx;
		}

		.page-body {
			flex: 1;
			overflow: auto;
		}

		.page-footer {
			padding: 20rpx 30rpx;
			border-top: 1px solid #eee;

			.safe-area-inset-bottom {
				height: env(safe-area-inset-bottom);
			}
		}
	}

	.second-list {
		padding: 20rpx 0 0;

		.second-item {
			display: flex;
			justify-content: space-between;
			align-items: center;
			gap: 20rpx;
			padding: 20rpx 0;

			&:not(:first-child) {
				border-top: 1rpx solid #f0f0f0;
			}
		}
	}

	.empty-tip {
		font-size: 24rpx;
		color: #999;
		text-align: center;
		padding: 40rpx 0;
	}

	.u-form-item {
		::v-deep .u-form-item--left {
			align-items: start;
		}
	}
</style>