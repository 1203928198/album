<template>
	<view>
		<u-popup v-model="show" mode="bottom" closeable @close="onClose">
			<view style="font-size: 28rpx; text-align: center; padding: 16rpx 0">设置规格</view>
			<view class="spec-list">
				<view style="
            display: flex;
            justify-content: flex-end;
            gap: 16rpx;
            margin-top: 12rpx;
            color: #2c7bed;
          ">
					<template v-if="!enableEdit && !enableDeleted">
						<view class="button" @click="enableEdit = true"> 编辑 </view>
						<view class="button" @click="enableDeleted = true"> 删除 </view>
					</template>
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
			</view>
			<view class="footer">
				<u-button class="button" shape="circle" @click="setSpecDetail"
					:disabled="!hasCheckedItems">多规格多价格</u-button>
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
				specList: [],
				specDetailList: [],
				defaultPrice: 0, // 默认价格
				defaultStock: 0, // 默认库存
				fillOtherPricesFromDefault: true,
				defaultPrices: null,
				originalSpecList: [], // 保存原始规格列表
				originalSpecDetailList: [], // 保存原始规格明细
				userId: null, // 用户ID
				attrTagLibrary: {
					SPEC: [],
					COLOR: []
				},
				attrTagOriginalCustomNameById: {
					SPEC: {},
					COLOR: {}
				}
			};
		},
		computed: {
			hasCheckedItems() {
				return this.specList.some(spec =>
					spec.children.some(child => child.isChecked)
				);
			}
		},
		methods: {
			async open(specList, specDetailList, defaultPrice = 0, defaultStock = 0, options = {}) {
				return new Promise((resolve) => {
					this.resolve = resolve;

					// 获取用户ID
					this.userId = getCurrentUserId() || null;

					// 保存默认价格和库存
					this.defaultPrice = defaultPrice;
					this.defaultStock = defaultStock;
					const normalizedDefaultPrices = (options && options.defaultPrices && typeof options.defaultPrices === "object")
						? this.normalizeDefaultPrices(options.defaultPrices)
						: null;
					const hasDefaultPrices = !!(normalizedDefaultPrices && Object.keys(normalizedDefaultPrices).length > 0);
					this.defaultPrices = hasDefaultPrices ? normalizedDefaultPrices : null;
					this.fillOtherPricesFromDefault = options.fillOtherPricesFromDefault !== undefined
						? !!options.fillOtherPricesFromDefault
						: !hasDefaultPrices;

					// 保存原始数据用于取消操作时恢复
					this.originalSpecList = JSON.parse(JSON.stringify(specList || []));
					this.originalSpecDetailList = JSON.parse(JSON.stringify(specDetailList || []));

					// 处理规格列表（规格在前，颜色在后）
					this.processSpecList(specList);

					// 处理规格明细
					this.specDetailList = this.processSpecDetailList(specDetailList);

					this.show = true;
					this.loadAttrTagsToSpecList();

					if (options && options.openSpecDetail) {
						this.$nextTick(() => {
							if (!this.hasCheckedItems) return;
							this.setSpecDetail();
						});
					}
				});
			},

			async openSpecDetailDirect(specList, specDetailList, defaultPrice = 0, defaultStock = 0, options = {}) {
				return new Promise((resolve) => {
					const run = async () => {
						this.resolve = resolve;
						this.userId = getCurrentUserId() || null;
						this.defaultPrice = defaultPrice;
						this.defaultStock = defaultStock;
						const normalizedDefaultPrices = (options && options.defaultPrices && typeof options.defaultPrices === "object")
							? this.normalizeDefaultPrices(options.defaultPrices)
							: null;
						const hasDefaultPrices = !!(normalizedDefaultPrices && Object.keys(normalizedDefaultPrices).length > 0);
						this.defaultPrices = hasDefaultPrices ? normalizedDefaultPrices : null;
						this.fillOtherPricesFromDefault = options.fillOtherPricesFromDefault !== undefined
							? !!options.fillOtherPricesFromDefault
							: !hasDefaultPrices;

						this.originalSpecList = JSON.parse(JSON.stringify(specList || []));
						this.originalSpecDetailList = JSON.parse(JSON.stringify(specDetailList || []));

						this.processSpecList(specList);
						this.specDetailList = this.processSpecDetailList(specDetailList);

						if (!this.hasCheckedItems) {
							const result = {
								specList: this.specList,
								specDetailList: this.specDetailList
							};
							this.resolve(result);
							this.resolve = null;
							return;
						}

						const specDetails = this.generateSpecDetails(this.specDetailList);
						const res = await this.$refs.editSpecDetailDialog.open(specDetails);
						if (res) {
							this.specDetailList = res;
						}
						const result = {
							specList: this.specList,
							specDetailList: this.specDetailList
						};
						this.resolve(result);
						this.resolve = null;
					};
					run();
				});
			},

			normalizeDefaultPrices(input) {
				const result = {};
				["price", "price1", "price2", "price3", "price4"].forEach((key) => {
					const n = Number(input[key]);
					if (Number.isFinite(n) && n > 0) {
						result[key] = n;
					}
				});
				return result;
			},

			getDefaultPriceForField(field) {
				if (this.defaultPrices && Object.prototype.hasOwnProperty.call(this.defaultPrices, field)) {
					return Number(this.defaultPrices[field]) || 0;
				}
				if (field === "price") return Number(this.defaultPrice) || 0;
				if (this.fillOtherPricesFromDefault) return Number(this.defaultPrice) || 0;
				return 0;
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

					this.mergeTagVOsIntoSpec("rule", specTags);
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

			// 处理规格列表：规格在前，颜色在后
			processSpecList(specList) {
				if (specList && specList.length > 0) {
					const firstItem = specList[0];

					console.log('处理规格列表，第一项数据:', firstItem);

					// 检查是否是后端接口返回的规格明细格式
					if (firstItem.specName && firstItem.specValue) {
						console.log('检测到后端数据格式，总条数:', specList.length);
						// 这是规格明细格式，需要转换为选项格式
						this.specList = this.convertApiSpecsToOptions(specList);
						console.log('转换后的规格列表:', this.specList);
					} else if (firstItem.title && firstItem.children) {
						// 已经是选项格式，确保规格在前，颜色在后
						this.specList = this.normalizeSpecList(specList);
					} else {
						// 未知格式，使用默认规格
						this.specList = this.getDefaultSpecList();
					}
				} else {
					// 没有数据，使用默认规格
					this.specList = this.getDefaultSpecList();
				}
			},

			// 将后端API规格明细转换为前端选项格式
			convertApiSpecsToOptions(apiSpecs) {
				console.log('[convertApiSpecsToOptions] 开始转换后端数据，条数:', apiSpecs.length);

				const result = [];

				if (apiSpecs.length === 0) {
					// 返回默认空规格
					return [{
							title: "规格",
							key: "rule",
							children: []
						},
						{
							title: "颜色",
							key: "color",
							children: []
						}
					];
				}

				// 收集所有规格值
				const sizeRuleValues = new Set(); // 尺码/规格值
				const colorValues = new Set(); // 颜色值

				// 判断是否是旧格式（尺码作为规格名）
				const isOldFormat = apiSpecs.some(item =>
					item.specName === "尺码" ||
					(item.specName && item.specName.includes("尺码"))
				);

				// 遍历数据，提取规格值
				apiSpecs.forEach((item, index) => {
					// 处理尺码/规格值
					if (item.specValue) {
						sizeRuleValues.add(item.specValue);
					}

					// 处理颜色值
					if (item.subSpecValue) {
						colorValues.add(item.subSpecValue);
					}
				});

				console.log('提取到的尺码/规格值:', Array.from(sizeRuleValues));
				console.log('提取到的颜色值:', Array.from(colorValues));

				// 第一个规格：尺码或规格
				const sizeRuleTitle = isOldFormat ? "尺码" : "规格";
				if (sizeRuleValues.size > 0) {
					result.push({
						title: sizeRuleTitle,
						key: "rule",
						children: Array.from(sizeRuleValues).map(value => ({
							name: value,
							isChecked: true
						}))
					});
				} else {
					result.push({
						title: "规格",
						key: "rule",
						children: []
					});
				}

				// 第二个规格：颜色
				if (colorValues.size > 0) {
					result.push({
						title: "颜色",
						key: "color",
						children: Array.from(colorValues).map(value => ({
							name: value,
							isChecked: true
						}))
					});
				} else {
					result.push({
						title: "颜色",
						key: "color",
						children: []
					});
				}

				console.log('[convertApiSpecsToOptions] 转换结果:', result);
				return result;
			},

			// 处理规格明细列表
			processSpecDetailList(specDetailList) {
				if (!specDetailList || specDetailList.length === 0) {
					return [];
				}

				console.log('processSpecDetailList - 原始数据:', specDetailList);

				// 如果是字符串，尝试解析
				if (typeof specDetailList === 'string') {
					try {
						specDetailList = JSON.parse(specDetailList);
						console.log('解析后的数据:', specDetailList);
					} catch (e) {
						console.error('解析规格明细失败:', e);
						return [];
					}
				}

				// 确保每个明细项都有正确的字段
				return specDetailList.map(item => {
					const toFloatOrNull = (v) => {
						const n = parseFloat(v);
						return Number.isFinite(n) ? n : null;
					};
					const toIntOrNull = (v) => {
						const n = parseInt(v);
						return Number.isFinite(n) ? n : null;
					};

					const price = toFloatOrNull(item.price);
					const price1 = toFloatOrNull(item.price1);
					const price2 = toFloatOrNull(item.price2);
					const price3 = toFloatOrNull(item.price3);
					const price4 = toFloatOrNull(item.price4);
					const stockRaw = toIntOrNull(item.stock);
					const stock = (stockRaw != null && stockRaw > 900000) ? null : stockRaw;
					const weightRaw = toFloatOrNull(item.weight);
					const weight = (weightRaw != null && weightRaw <= 0) ? null : weightRaw;

					return {
						specName: item.specName || "", // 使用原始specName
						specValue: item.specValue || "",
						subSpecName: item.subSpecName || "", // 使用原始subSpecName
						subSpecValue: item.subSpecValue || "",
						price: price ?? this.getDefaultPriceForField("price"),
						price1: price1 ?? this.getDefaultPriceForField("price1"),
						price2: price2 ?? this.getDefaultPriceForField("price2"),
						price3: price3 ?? this.getDefaultPriceForField("price3"),
						price4: price4 ?? this.getDefaultPriceForField("price4"),
						stock: stock ?? this.defaultStock,
						weight: weight,
						image: this.processImageField(item.image)
					};
				});
			},


			// 处理图片字段
			processImageField(image) {
				if (!image) return [];

				if (typeof image === 'string') {
					try {
						return JSON.parse(image);
					} catch (e) {
						// 如果不是JSON格式，可能是单个图片URL
						return [image];
					}
				}

				if (Array.isArray(image)) {
					return image;
				}

				return [];
			},



			// 获取默认规格列表：规格在前，颜色在后
			getDefaultSpecList() {
				return [{
						title: "规格",
						key: "rule",
						children: [],
					},
					{
						title: "颜色",
						key: "color",
						children: [],
					},
				];
			},

			normalizeSpecList(specList) {
				// 深拷贝
				const normalizedList = JSON.parse(JSON.stringify(specList || []));

				// 确保规格在前，颜色在后
				const ruleSpec = normalizedList.find(spec =>
					spec.key === 'rule' ||
					spec.title === '规格' ||
					spec.title === '尺码'
				);
				const colorSpec = normalizedList.find(spec =>
					spec.key === 'color' ||
					spec.title === '颜色'
				);

				const result = [];

				// 添加规格规格
				if (ruleSpec) {
					// 统一转换为"规格"
					ruleSpec.title = "规格";
					ruleSpec.key = "rule";
					result.push(ruleSpec);
				} else {
					result.push({
						title: "规格",
						key: "rule",
						children: []
					});
				}

				// 添加颜色规格
				if (colorSpec) {
					colorSpec.title = "颜色";
					colorSpec.key = "color";
					result.push(colorSpec);
				} else {
					result.push({
						title: "颜色",
						key: "color",
						children: []
					});
				}

				return result;
			},
			async confirm() {
				try {
					if (this.userId) {
						await this.syncAttrTags();
					}

					// 生成规格明细
					const specDetails = this.generateSpecDetails(this.specDetailList);

					// 调用后端API保存规格
					const result = {
						specList: this.specList,
						specDetailList: specDetails
					};
					// 自动保存到模板（如果用户已登录）
					if (this.userId && specDetails.length > 0) {
						try {
							await this.saveToTemplate(specDetails);
							console.log('规格模板保存成功');
							uni.showToast({
								title: '规格已保存到模板',
								icon: 'success',
								duration: 1500
							});
						} catch (templateError) {
							console.warn('模板保存失败，但不影响规格设置:', templateError);
							// 继续执行，不阻塞主流程
						}
					}
					this.resolve(result);
					this.show = false;
				} catch (error) {
					console.error('保存规格失败:', error);
					uni.showToast({
						title: '保存失败',
						icon: 'none'
					});
				}
			},

			getRequestFn(name) {
				const fn = this[name] || (this.root && this.root[name]);
				return fn ? fn.bind(this.root || this) : null;
			},

			async syncAttrTags() {
				const tasks = [{
						specKey: "rule",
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

			// 保存到模板接口
			async saveToTemplate(specDetails) {
				try {
					const templateDTO = {
						templateName: '我的规格模板',
						description: '自动保存的规格模板',
						specItems: specDetails.map(item => ({
							specName: item.specName || "规格",
							specValue: item.specValue || "",
							subSpecName: item.subSpecName || "颜色",
							subSpecValue: item.subSpecValue || "",
							price: item.price || 0,
							price1: item.price1 || 0,
							price2: item.price2 || 0,
							price3: item.price3 || 0,
							price4: item.price4 || 0,
							stock: item.stock || 0,
							weight: item.weight || 0,
							image: Array.isArray(item.image) ? JSON.stringify(item.image) : (item
								.image || "")
						}))
					};
					console.log('templateDTO', templateDTO)

					const templateRes = await this.$post("/product/specs/template/save", templateDTO, {
						showLoading: false,
					});

					if (templateRes.success || templateRes.code === 200) {
						console.log('规格模板保存成功');
					}
				} catch (error) {
					console.error('保存模板失败:', error);
					// 不阻止主流程，模板保存失败不影响规格设置
				}
			},

			// 生成规格明细（确保规格在前，颜色在后）
			generateSpecDetails(existingDetails = []) {
				if (typeof existingDetails === 'string') {
					try {
						existingDetails = JSON.parse(existingDetails);
					} catch (e) {
						console.error('解析规格明细失败:', e);
						existingDetails = [];
					}
				}

				// 获取规格和颜色规格
				const ruleSpec = this.specList.find(s => 
				  s.title === '规格' || 
				  s.title === '尺码'
				);
				const colorSpec = this.specList.find(s => s.title === '颜色');

				const rules = ruleSpec ? ruleSpec.children.filter(c => c.isChecked).map(c => c.name) : [];
				const colors = colorSpec ? colorSpec.children.filter(c => c.isChecked).map(c => c.name) : [];

				console.log('生成规格明细: rules=', rules, 'colors=', colors);

				const details = [];

				// 处理既有规格又有颜色的情况
				if (rules.length > 0 && colors.length > 0) {
					rules.forEach(rule => {
						colors.forEach(color => {
							// 查找现有的规格明细
							const existingDetail = existingDetails.find(d =>
								d.specValue === rule && d.subSpecValue === color
							);

							if (existingDetail) {
								details.push({
									...existingDetail,
									specName: "规格", // 确保specName正确
									specValue: rule,
									subSpecName: "颜色", // 确保subSpecName正确
									subSpecValue: color
								});
							} else {
								details.push({
									specName: "规格",
									specValue: rule,
									subSpecName: "颜色",
									subSpecValue: color,
									price: this.getDefaultPriceForField("price"),
									price1: this.getDefaultPriceForField("price1"),
									price2: this.getDefaultPriceForField("price2"),
									price3: this.getDefaultPriceForField("price3"),
									price4: this.getDefaultPriceForField("price4"),
									stock: this.defaultStock,
									weight: 0,
									image: []
								});
							}
						});
					});
				}
				// 处理只有规格的情况
				else if (rules.length > 0) {
					rules.forEach(rule => {
						const existingDetail = existingDetails.find(d =>
							d.specValue === rule && (!d.subSpecValue || d.subSpecValue === '')
						);

						if (existingDetail) {
							details.push({
								...existingDetail,
								specName: "规格",
								specValue: rule,
								subSpecName: "",
								subSpecValue: ""
							});
						} else {
							details.push({
								specName: "规格",
								specValue: rule,
								subSpecName: "",
								subSpecValue: "",
								price: this.getDefaultPriceForField("price"),
								price1: this.getDefaultPriceForField("price1"),
								price2: this.getDefaultPriceForField("price2"),
								price3: this.getDefaultPriceForField("price3"),
								price4: this.getDefaultPriceForField("price4"),
								stock: this.defaultStock,
								weight: 0,
								image: []
							});
						}
					});
				}
				// 处理只有颜色的情况
				else if (colors.length > 0) {
					colors.forEach(color => {
						const existingDetail = existingDetails.find(d =>
							d.subSpecValue === color && (!d.specValue || d.specValue === '')
						);

						if (existingDetail) {
							details.push({
								...existingDetail,
								specName: "",
								specValue: "",
								subSpecName: "颜色",
								subSpecValue: color
							});
						} else {
							details.push({
								specName: "",
								specValue: "",
								subSpecName: "颜色",
								subSpecValue: color,
								price: this.getDefaultPriceForField("price"),
								price1: this.getDefaultPriceForField("price1"),
								price2: this.getDefaultPriceForField("price2"),
								price3: this.getDefaultPriceForField("price3"),
								price4: this.getDefaultPriceForField("price4"),
								stock: this.defaultStock,
								weight: 0,
								image: []
							});
						}
					});
				}
				// 单规格商品
				else {
					const existingDetail = existingDetails.find(d =>
						(!d.specValue || d.specValue === '') && (!d.subSpecValue || d.subSpecValue === '')
					);

					if (existingDetail) {
						details.push({
							...existingDetail
						});
					} else {
						details.push({
							specName: "",
							specValue: "",
							subSpecName: "",
							subSpecValue: "",
							price: this.getDefaultPriceForField("price"),
							price1: this.getDefaultPriceForField("price1"),
							price2: this.getDefaultPriceForField("price2"),
							price3: this.getDefaultPriceForField("price3"),
							price4: this.getDefaultPriceForField("price4"),
							stock: this.defaultStock,
							weight: 0,
							image: []
						});
					}
				}

				console.log('生成的规格明细:', details);
				return details;
			},
			async setSpecDetail() {
				// 先生成规格明细再编辑
				const specDetails = this.generateSpecDetails(this.specDetailList);
				const res = await this.$refs.editSpecDetailDialog.open(specDetails);
				if (res) {
					this.specDetailList = res;
				}
			},

			handleAdd(spec) {
				this.$refs.editSpecTagDialog.open(`添加${spec.title}`).then((res) => {
					if (res) {
						spec.children.push({
							name: res,
							isChecked: true, // 新增的默认选中
						});
					}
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
				// 只有在非编辑和删除模式下才切换选中状态
				tag.isChecked = !tag.isChecked;
			},

			handleEdit(spec, tag) {
				this.$refs.editSpecTagDialog
					.open(`编辑${spec.title}`, tag.name)
					.then((res) => {
						if (res) {
							tag.name = res;
						}
					});
			},

			onClose() {
				this.enableEdit = false;
				this.enableDeleted = false;

				// 关闭时不返回数据，让父组件知道这是取消操作
				if (this.resolve) {
					this.resolve(null);
					this.resolve = null;
				}

				this.show = false;
			}
		}
	};
</script>

<style scoped lang="scss">
	.spec-list {
		min-height: 640rpx;
		overflow: auto;
		padding: 16rpx 24rpx;

		.spec-item {
			margin-bottom: 30rpx;

			.header {
				display: flex;
				align-items: center;
				justify-content: space-between;

				.title {
					font-size: 26rpx;
				}
			}

			.tags {
				margin-top: 16rpx;
				display: flex;
				gap: 16rpx;
				flex-wrap: wrap;

				.tag {
					height: 52rpx;
					padding: 0 20rpx;
					background-color: #f0f0f0;
					border-radius: 6rpx;
					color: #666;
					display: flex;
					align-items: center;
					justify-content: center;
					font-size: 20rpx;
					gap: 16rpx;
					cursor: pointer;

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
		padding: 16rpx 24rpx;
		gap: 16rpx;
		display: flex;

		.button {
			flex: 1;
		}
	}
</style>
