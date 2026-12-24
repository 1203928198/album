<template>
	<view>
		<u-popup v-model="show" mode="bottom" :closeOnClickOverlay="false" closeable @close="onClose">

			<view class="spec-list">
				<view style="" class="title">设置规格</view>
				<view class="operation">
					<view class="custom-close-btn">
					</view>
					<view class="edit" v-if="!enableEdit && !enableDeleted">
						<view class="button" @click="enableEdit = true"> 编辑 </view>
						<view class="button" @click="enableDeleted = true"> 删除 </view>
					</view>
					<view v-else class="button" @click="
		  	  () => {
		  	    enableEdit = false;
		  	    enableDeleted = false;
		  	  }
		  	">
						恢复
					</view>

				</view>


				<view class="spec-item" v-for="(spec, index) in specList" :key="index">
					<view class="header">
						<view class="title"> 选择{{ spec.title }} </view>
					</view>
					<view class="tags">
						<view class="tag" v-for="(tag, tagIndex) in spec.children" :key="tagIndex"
							@click="clickTag(spec, tag, tagIndex)" :class="{ 'is-checked': tag.isChecked }">
							{{ tag.name }}
							<u-icon name="close" v-if="enableDeleted"></u-icon>
							<u-icon name="edit-pen" v-if="enableEdit"></u-icon>
						</view>
						<view class="tag add" @click="handleAdd(spec)" v-if="!enableEdit && !enableDeleted">
							<u-icon name="plus"></u-icon>
						</view>
					</view>
				</view>
				<!-- {{ Object.keys(specDetailHistory) }}
        <div>
          <div v-for="(item, index) in specDetailList" :key="index">
            {{ item }}
          </div>
        </div> -->
			</view>
			<view class="footer">
				<u-button class="button" shape="circle" @click="setSpecDetail"
					:disabled="!specDetailList.length">多规格多价格</u-button>
				<u-button class="button" shape="circle" type="primary" @click="confirm">确定</u-button>
			</view>
			<view class="safe-area-inset-bottom"></view>
		</u-popup>
		<EditSpecTagDialog ref="editSpecTagDialog"></EditSpecTagDialog>
		<EditSpecDetailDialog ref="editSpecDetailDialog"></EditSpecDetailDialog>
	</view>
</template>

<script>
	import EditSpecTagDialog from "./EditSpecTagDialog.vue";
	import EditSpecDetailDialog from "./EditSpecDetailDialog.vue";
	import { getCurrentUserId } from "@/utils/contact.js";

	export default {
		components: {
			EditSpecTagDialog,
			EditSpecDetailDialog
		},
		inject: ["root"],
		data() {
			return {
				resolve: null,
				show: false,
				enableDeleted: false,
				enableEdit: false,
				userId: null,
				attrTagLibrary: {
					SPEC: [],
					COLOR: []
				},
				attrTagOriginalCustomNameById: {
					SPEC: {},
					COLOR: {}
				},
				specList: [{
						title: "颜色",
						key: "color",
						children: [{
								name: "黑色",
								isChecked: false,
							},
							{
								name: "白色",
								isChecked: false,
							},
						],
					},
					{
						title: "规格",
						key: "spec",
						children: [{
								name: "36",
								isChecked: false,
							},
							{
								name: "37",
								isChecked: false,
							},
						],
					},
				],
				specDetailList: [],
			};
		},
		computed: {
			// enableSpecDetail() {
			//   return this.specList.some((item) =>
			//     item.children.some((c) => c.isChecked)
			//   );
			// },
			checkedItems() {
				return this.specList.map((item) => {
					return {
						key: item.key,
						title: item.title,
						children: item.children
							.filter((c) => c.isChecked)
							.map((c) => ({
								name: c.name
							})),
					};
				});
			},
			specDetailHistory() {
				return this.root.specDetailHistory;
			},
		},
		watch: {
			checkedItems() {
				console.log("checkedItems");
				this.specDetailList = this.getSpecDetailList(this.checkedItems);
				this.specDetailList.forEach((item, index) => {
					const historyItem = this.specDetailHistory[item.key];
					if (historyItem) {
						this.specDetailList[index] = historyItem;
					}
				});
			},
		},
		methods: {
			open(specList, specDetailList) {
				return new Promise((resolve, reject) => {
					this.resolve = resolve;
					this.userId = getCurrentUserId() || null;
					specList.forEach((item) => {
						const findItem = this.specList.find((i) => i.key === item.key);
						item.children.forEach((c) => {
							const findChild = findItem.children.find((i) => i.name === c.name);
							if (findChild) {
								findChild.isChecked = true;
							} else {
								findItem.children.push({
									name: c.name,
									isChecked: true,
								});
							}
						});
					});
					this.specDetailList = specDetailList;
					console.log(specDetailList);
					console.log(this.specDetailList);
					this.show = true;
					this.loadAttrTagsToSpecList();
				});
			},
			async loadAttrTagsToSpecList() {
				try {
					const [specTags, colorTags] = await Promise.all([
						this.fetchAttrTags("SPEC"),
						this.fetchAttrTags("COLOR"),
					]);

					this.attrTagLibrary = {
						SPEC: Array.isArray(specTags) ? specTags : [],
						COLOR: Array.isArray(colorTags) ? colorTags : []
					};

					this.attrTagOriginalCustomNameById = {
						SPEC: (this.attrTagLibrary.SPEC || [])
							.filter((t) => t && !Number(t.isSystem) && String(t.ownerUserId) === String(this.userId))
							.reduce((acc, t) => {
								if (t.id != null) acc[String(t.id)] = t.name;
								return acc;
							}, {}),
						COLOR: (this.attrTagLibrary.COLOR || [])
							.filter((t) => t && !Number(t.isSystem) && String(t.ownerUserId) === String(this.userId))
							.reduce((acc, t) => {
								if (t.id != null) acc[String(t.id)] = t.name;
								return acc;
							}, {}),
					};

					this.mergeTagVOsIntoSpec("spec", specTags);
					this.mergeTagVOsIntoSpec("color", colorTags);
				} catch (e) {
					console.warn("加载规格/颜色标签库失败:", e);
				}
			},

			async fetchAttrTags(type) {
				try {
					const getFn = this.$get || (this.root && this.root.$get);
					if (!getFn) return [];
					const res = await getFn.call(
						this.root || this,
						"/product/attr-tags", {
							type,
							scope: "ALL"
						}, {
							showLoading: false,
						}
					);

					if (res && (res.code === 200 || res.success)) {
						return Array.isArray(res.data) ? res.data : [];
					}
					return [];
				} catch (e) {
					return [];
				}
			},

			mergeTagVOsIntoSpec(specKey, tagVOList) {
				const spec = this.specList.find((s) => s && s.key === specKey);
				if (!spec) return;

				if (!Array.isArray(spec.children)) {
					spec.children = [];
				}

				spec.children = spec.children
					.map((c) => {
						const name = (c && c.name ? String(c.name) : "").trim();
						if (!name) return null;
						return {
							...c,
							name,
							isChecked: !!c.isChecked,
						};
					})
					.filter(Boolean);

				const existingByLower = new Map();
				spec.children.forEach((c) => {
					const key = String(c.name || "").trim().toLowerCase();
					if (!key) return;
					existingByLower.set(key, c);
				});

				(tagVOList || []).forEach((vo) => {
					const name = (vo && vo.name ? String(vo.name) : "").trim();
					if (!name) return;
					const key = name.toLowerCase();
					const existed = existingByLower.get(key);
					if (existed) {
						if (existed.id == null && vo.id != null) existed.id = vo.id;
						if (existed.isSystem == null && vo.isSystem != null) existed.isSystem = vo.isSystem;
						if (existed.ownerUserId == null && vo.ownerUserId != null) existed.ownerUserId = vo.ownerUserId;
						if (existed.colorHex == null && vo.colorHex != null) existed.colorHex = vo.colorHex;
						return;
					}

					const newTag = {
						name,
						isChecked: false,
						id: vo.id,
						isSystem: vo.isSystem,
						ownerUserId: vo.ownerUserId,
						colorHex: vo.colorHex
					};
					spec.children.push(newTag);
					existingByLower.set(key, newTag);
				});
			},
			async confirm() {
				if (this.userId) {
					await this.syncAttrTags();
				}
				this.resolve({
					specList: this.checkedItems,
					specDetailList: this.specDetailList,
				});
				this.show = false;
			},

			getRequestFn(name) {
				const fn = this[name] || (this.root && this.root[name]);
				return fn ? fn.bind(this.root || this) : null;
			},

			async syncAttrTags() {
				const tasks = [{
						specKey: "spec",
						type: "SPEC"
					},
					{
						specKey: "color",
						type: "COLOR"
					},
				];

				for (const t of tasks) {
					await this.syncAttrTagsForType(t.type, t.specKey);
				}
			},

			async syncAttrTagsForType(type, specKey) {
				const spec = this.specList.find((s) => s && s.key === specKey);
				if (!spec || !Array.isArray(spec.children)) return;

				const postFn = this.getRequestFn("$post");
				const putFn = this.getRequestFn("$put");
				const deleteFn = this.getRequestFn("$delete");
				if (!postFn || !putFn || !deleteFn) return;

				const library = Array.isArray(this.attrTagLibrary[type]) ? this.attrTagLibrary[type] : [];
				const libraryNameSet = new Set(
					library.map((t) => (t && t.name ? String(t.name) : "").trim().toLowerCase()).filter(Boolean)
				);
				const libraryByLowerName = new Map(
					library
						.map((t) => {
							const name = (t && t.name ? String(t.name) : "").trim();
							if (!name) return null;
							return [name.toLowerCase(), t];
						})
						.filter(Boolean)
				);

				const originalMap = this.attrTagOriginalCustomNameById[type] || {};
				const originalCustomIds = new Set(Object.keys(originalMap).map((id) => String(id)));

				const currentCustomTags = spec.children.filter((t) =>
					t && t.id != null && !Number(t.isSystem) && String(t.ownerUserId) === String(this.userId)
				);
				const currentCustomIdSet = new Set(currentCustomTags.map((t) => String(t.id)));

				for (const id of originalCustomIds) {
					if (!currentCustomIdSet.has(id)) {
						try {
							const res = await deleteFn(`/product/attr-tags/${id}`, {}, {
								showLoading: false,
							});
							if (res && !(res.code === 200 || res.success)) {
								console.warn("删除标签失败:", res);
							}
						} catch (e) {
							console.warn("删除标签失败:", e);
						}
					}
				}

				for (const tag of currentCustomTags) {
					const id = String(tag.id);
					const oldName = (originalMap && originalMap[id] ? String(originalMap[id]) : "").trim();
					const newName = (tag && tag.name ? String(tag.name) : "").trim();
					if (!newName) continue;
					if (oldName && oldName !== newName) {
						try {
							const res = await putFn(`/product/attr-tags/${id}`, {
								name: newName
							}, {
								showLoading: false,
							});
							if (res && !(res.code === 200 || res.success)) {
								console.warn("修改标签失败:", res);
							}
						} catch (e) {
							console.warn("修改标签失败:", e);
						}
					}
				}

				for (const tag of spec.children) {
					if (!tag || tag.id != null) continue;
					const name = (tag.name ? String(tag.name) : "").trim();
					if (!name) continue;
					const key = name.toLowerCase();
					if (libraryNameSet.has(key)) {
						const existed = libraryByLowerName.get(key);
						if (existed && existed.id != null) {
							tag.id = existed.id;
							tag.isSystem = existed.isSystem;
							tag.ownerUserId = existed.ownerUserId;
							tag.colorHex = existed.colorHex;
						}
						continue;
					}
					libraryNameSet.add(key);
					try {
						const res = await postFn("/product/attr-tags", {
							type,
							name
						}, {
							showLoading: false,
						});
						if (res && (res.code === 200 || res.success)) {
							const vo = res.data || {};
							if (vo && vo.id != null) {
								tag.id = vo.id;
								tag.isSystem = vo.isSystem;
								tag.ownerUserId = vo.ownerUserId;
								tag.colorHex = vo.colorHex;
							}
						} else {
							console.warn("新增标签失败:", res);
						}
					} catch (e) {
						console.warn("新增标签失败:", e);
					}
				}
			},
			async setSpecDetail() {
				const res = await this.$refs.editSpecDetailDialog.open(
					this.specDetailList
				);
				this.specDetailList = res;
			},
			handleAdd(spec) {
				this.$refs.editSpecTagDialog.open(`添加${spec.title}`).then((res) => {
					spec.children.push({
						name: res,
						isChecked: false,
					});
				});
			},
			handleEdit(spec, tag) {
				this.$refs.editSpecTagDialog
					.open(`编辑${spec.title}`, tag.name)
					.then((res) => {
						tag.name = res;
					});
			},
			clickTag(spec, tag, tagIndex) {
				if (this.enableDeleted) {
					if (Number(tag && tag.isSystem)) {
						uni.showToast({
							title: '系统标签不可删除',
							icon: 'none'
						});
						return;
					}
					if (
						tag &&
						tag.id != null &&
						String(tag.ownerUserId || "") &&
						String(tag.ownerUserId) !== String(this.userId)
					) {
						uni.showToast({
							title: '他人标签不可删除',
							icon: 'none'
						});
						return;
					}
					spec.children.splice(tagIndex, 1);
					return;
				}
				if (this.enableEdit) {
					if (Number(tag && tag.isSystem)) {
						uni.showToast({
							title: '系统标签不可编辑',
							icon: 'none'
						});
						return;
					}
					if (
						tag &&
						tag.id != null &&
						String(tag.ownerUserId || "") &&
						String(tag.ownerUserId) !== String(this.userId)
					) {
						uni.showToast({
							title: '他人标签不可编辑',
							icon: 'none'
						});
						return;
					}
					this.handleEdit(spec, tag);
					return;
				}
				tag.isChecked = !tag.isChecked;
			},
			onClose() {
				this.specList.forEach((item) => {
					item.children.forEach((c) => {
						c.isChecked = false;
					});
				});
				this.specDetailList = [];
				this.show = false
			},
			getDescartes(elements) {
				const end = elements.length - 1,
					result = [];

				function addTo(curr, start) {
					const first = elements[start],
						last = start === end;
					for (let i = 0; i < first.length; ++i) {
						const copy = curr.slice();
						copy.push(first[i]);
						if (last) {
							result.push(copy);
						} else {
							addTo(copy, start + 1);
						}
					}
				}
				if (elements.length) addTo([], 0);
				return result;
			},
			getSpecDetailList(list) {
				let arr = list.map((item) => item.children.map((child) => child.name));
				arr = arr.filter((item) => item.length > 0);

				// arr.forEach((element) => {
				//   if (element.length === 0) {
				//     element.push("");
				//   }
				// });
				const descartes = this.getDescartes(arr);

				const res = descartes.map((item) => {
					return {
						key: item.join(","),
						keyArr: item,
						price1: "",
						price2: "",
						price3: "",
						price4: "",
						price5: "",
						fileList: [],
					};
				});
				return res;
			},
		},
	};
</script>

<style scoped lang="scss">
	.custom-close-btn {
		display: flex;
		align-items: flex-end;
	}

	.spec-list {
		min-height: 800rpx;
		overflow: auto;
		padding: 20rpx 30rpx;
		display: flex;
		flex-direction: column;

		.title {
			font-size: 36rpx;
			text-align: center;
			padding: 20rpx 0
		}

		.operation {
			display: flex;
			align-items: center;
			justify-content: space-between;
			margin-top: 16rpx;
			color: #2c7bed;

			.edit {
				display: flex;
				align-items: center;
				gap: 20rpx;

			}
		}

		.spec-item {
			margin-bottom: 40rpx;

			.header {
				display: flex;
				align-items: center;
				justify-content: space-between;

				.title {
					font-size: 32rpx;
				}
			}

			.tags {
				margin-top: 20rpx;
				display: flex;
				gap: 20rpx;

				.tag {
					height: 60rpx;
					padding: 0 24rpx;
					background-color: #f0f0f0;
					border-radius: 8rpx;
					color: #666;
					display: flex;
					align-items: center;
					justify-content: center;
					font-size: 22rpx;
					gap: 20rpx;

					&.add {
						border: 1px dashed #ccc;
					}

					&.is-checked {
						background-color: #2c7bed;
						color: #fff;
					}
				}
			}
		}
	}

	.footer {
		padding: 20rpx 30rpx;
		gap: 20rpx;
		display: flex;

		.button {
			flex: 1;
		}
	}
</style>
