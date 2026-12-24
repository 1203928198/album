<template>
	<view class="my-page">
		<view class="page-body">
			<u-cell-group>
				<u-cell-item title="公开" label="所有粉丝可见" @click="form.type = '1'" :arrow="false">
					<template #icon>
						<u-checkbox shape="circle" :value="form.type === '1'"></u-checkbox>
					</template>
				</u-cell-item>
				<u-cell-item title="私密" label="仅自己可见" :arrow="false" @click="form.type = '2'">
					<template #icon>
						<u-checkbox shape="circle" :value="form.type === '2'"></u-checkbox>
					</template>
				</u-cell-item>
				<u-cell-item title="部分可见" label="选中的粉丝可见" @click="form.type = '3'" :arrow="false">
					<template #icon>
						<u-checkbox shape="circle" :value="form.type === '3'"> </u-checkbox>
					</template>
				</u-cell-item>
				<view style="padding: 20rpx 30rpx 20rpx 100rpx" v-if="form.type === '3'">
					<view style="color: #0274fd" @click="toTagPage">设置粉丝标签</view>
					<u-checkbox-group wrap style="margin-top: 20rpx">
						<u-checkbox v-model="item.checked" v-for="(item, index) in tagList" :key="index"
							:name="item.name">{{ item.name }}({{ item.count }}人)</u-checkbox>
					</u-checkbox-group>
				</view>
				<u-cell-item title="不给谁看" label="选中的粉丝不可见" @click="form.type = '4'" :arrow="false">
					<template #icon>
						<u-checkbox shape="circle" :value="form.type === '4'"> </u-checkbox>
					</template>
				</u-cell-item>
				<view style="padding: 20rpx 30rpx 20rpx 100rpx" v-if="form.type === '4'">
					<view style="color: #0274fd" @click="toTagPage">设置粉丝标签</view>
					<u-checkbox-group wrap style="margin-top: 20rpx">
						<u-checkbox v-model="item.checked" v-for="(item, index) in tagList" :key="index"
							:name="item.name">{{ item.name }}({{ item.count }}人)</u-checkbox>
					</u-checkbox-group>
				</view>
			</u-cell-group>
		</view>
		<view class="page-footer">
			<view class="my-footer-toolbar">
				<view class="buttons">
					<u-button class="button" shape="circle" type="primary" @click="confirm">确定</u-button>
				</view>
			</view>
			<view class="safe-area-inset-bottom"></view>
		</view>
	</view>
</template>

<script>
	export default {
		components: {},
		data() {
			return {
				form: {
					type: "1",
				},
				field: '',
				tagList: [], // 标签列表
				selectedTagIds: new Set(),
				hasLoadedOnce: false,
				isInitializing: true,
			};
		},
		onShow() {
			if (this.field && this.hasLoadedOnce && (this.form.type === '3' || this.form.type === '4')) {
				this.loadTagList();
			}
		},
		onLoad(options) {
			this.isInitializing = true;
			// 获取传递过来的字段名
			this.field = options.field || '';
			if (options.selected) {
				let selectedStr = String(options.selected);
				try {
					selectedStr = decodeURIComponent(selectedStr);
				} catch (e) {}
				const ids = selectedStr
					.split(',')
					.map(v => String(v).trim())
					.filter(v => v && v !== '0');
				this.selectedTagIds = new Set(ids);
			}
			if (options.type) {
				const t = String(options.type);
				if (t === '1' || t === '2' || t === '3' || t === '4') {
					this.form.type = t;
				}
			}
			this.isInitializing = false;
			if (this.form.type === '3' || this.form.type === '4') {
				this.loadTagList();
			}
		},
		watch: {
			"form.type"(val) {
				console.log(val);
				if (this.isInitializing) return;
				if ((val === '3' || val === '4') && (!this.tagList || this.tagList.length === 0)) {
					this.loadTagList();
				}
			},
		},
		methods: {
			confirm() {
				// 获取选中的标签
				const selectedTags = (this.form.type === '3' || this.form.type === '4') ?
					this.tagList.filter(item => item.checked) :
					[];

				const tagIds = selectedTags.map(tag => tag.id).filter(Boolean);
				console.log('选中的标签ID集合:', tagIds);

				// 尝试使用事件通道
				try {
					const eventChannel = this.getOpenerEventChannel();
					if (eventChannel && typeof eventChannel.emit === 'function') {
						eventChannel.emit("getRes", {
							type: this.form.type,
							users: tagIds,
						});
					} else {
						// 如果事件通道不可用，使用全局事件
						uni.$emit('audienceSettingChange', {
							field: this.field, // 传递字段名
							type: this.form.type,
							users: tagIds,
						});
					}
				} catch (error) {
					console.error('事件通道发送失败，使用全局事件:', error);
					uni.$emit('audienceSettingChange', {
						field: this.field, // 传递字段名
						type: this.form.type,
						users: tagIds,
					});
				}

				// 安全返回：检查页面栈
				const pages = getCurrentPages();
				if (pages.length > 1) {
					uni.navigateBack();
				} else {
					// 如果没有上一页，则关闭当前页面（或跳转到首页）
					// uni.redirectTo({
					//   url: '/pages/index/index' // 根据实际情况调整
					// });
				}
			},
			toTagPage() {
				uni.navigateTo({
					url: "/subpages/shop/customerTag/list",
				});
			},
			// 加载标签列表
			async loadTagList() {
				try {
					const res = await this.$get('/customer/tag/list');
					if (res.code === 200) {
						let currentCheckedIds;
						if (this.hasLoadedOnce) {
							// 如果已经加载过（如从标签管理页返回），保留当前用户的选择状态
							currentCheckedIds = new Set(
								this.tagList.filter(item => item.checked).map(item => String(item.id))
							);
						} else {
							// 首次加载，使用初始传入的选中项
							currentCheckedIds = this.selectedTagIds || new Set();
							this.hasLoadedOnce = true;
						}
						
						this.tagList = (res.data || []).map(item => ({
							...item,
							checked: currentCheckedIds.has(String(item.id)),
							count: item.children ? item.children.length : 0
						}));
					}
				} catch (error) {
					console.error('加载标签列表失败:', error);
				}
			},
		},
	};
</script>

<style scoped lang="scss"></style>
