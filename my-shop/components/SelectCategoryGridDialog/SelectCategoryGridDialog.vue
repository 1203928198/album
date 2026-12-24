<template>
	<view>
		<!--
			标签分类选择弹窗（公共组件）
			------------------------------------------------------------
			用途：
			  在「筛选」弹窗里选择商品标签分类（原 SelectCategoryDialog 的替代版）。
			  原版是「竖排列表 + 右侧圆圈」，本版按产品要求改成店铺分类页（图2）的数据形式：
			  左侧一级分类按钮，右侧二级标签图标网格，多选，勾选徽标固定在图标右上角。

			交互约定：
			  1. open(已选列表) 返回 Promise：确定 -> 返回新选择；取消/点遮罩/点关闭 -> 返回原选择。
			  2. 多选，切换左侧分类不会清空已选，可跨分类累计；左侧按钮右上角显示该分类已选数量。
			  3. 选中项的数据结构保持 { categoryId, id, categoryName }，
			     与页面里 getCategoryFilterValue() 取 id 的口径一致，避免上层再转换。

			数据来源（按优先级）：
			  1. props.dataList 传入分类树（一级分类带 children）-> 直接分组；
			  2. props.dataList 传入平铺的二级列表 + props.level1List 一级列表 -> 按 parentId 归组；
			  3. 都没传（或为空）-> 组件自己请求 /product/category/level/1 与 /level/2 兜底，
			     保证这个公共组件单独使用时也能跑起来。
			  注：parentId 为 0 的二级分类（没挂到任何一级下）统一归入「未分类」按钮。
		-->
		<u-popup v-model="show" mode="bottom" closeable length="80%" z-index="10090" @close="handleCancel">
			<view class="scg-dialog">
				<!-- 标题：左右留出关闭图标的距离，避免文字被 × 压住 -->
				<view class="scg-title">{{ title }}</view>

				<!-- 主体：左分类按钮 + 右标签网格，两栏各自独立滚动 -->
				<view class="scg-body">
					<!-- 左侧：一级分类按钮（图2 的左侧分类栏） -->
					<scroll-view scroll-y class="scg-nav" :show-scrollbar="false">
						<view v-for="(group, index) in groups" :key="group.id" class="scg-nav-item"
							:class="{ 'scg-nav-item--active': index === activeIndex }" @tap="handleSwitchGroup(index)">
							<!-- 选中态的左侧蓝色竖条（用元素实现，避免小程序端伪元素兼容问题） -->
							<view class="scg-nav-bar"></view>
							<text class="scg-nav-text">{{ group.name }}</text>
							<!-- 该分类下已选数量：跨分类多选时让用户知道哪些分类里还选着东西 -->
							<text v-if="groupSelectedCount(group) > 0" class="scg-nav-badge">{{ groupSelectedCount(group) }}</text>
						</view>
					</scroll-view>

					<!-- 右侧：当前分类的二级标签网格（图2 的右侧图标区） -->
					<scroll-view scroll-y class="scg-panel" :scroll-top="panelScrollTop" :show-scrollbar="false">
						<!-- 兜底请求进行中 -->
						<view v-if="loading" class="scg-state">
							<u-loading mode="circle" size="32" color="#3475f5"></u-loading>
							<text class="scg-state-text">标签加载中…</text>
						</view>

						<block v-else-if="activeGroup">
							<!-- 分组标题：蓝色竖条 + 分类名 + 标签数量 -->
							<view class="scg-panel-head">
								<view class="scg-panel-bar"></view>
								<text class="scg-panel-title">{{ activeGroup.name }}</text>
								<text class="scg-panel-count">{{ activeGroup.tags.length }} 个标签</text>
							</view>

							<view v-if="activeGroup.tags.length" class="scg-grid">
								<view v-for="tag in activeGroup.tags" :key="tag.id" class="scg-tag" @tap="toggleTag(tag)">
									<!-- 图标容器：外层不裁剪，勾选徽标才能压到图标右上角外侧 -->
									<view class="scg-thumb" :class="{ 'scg-thumb--selected': isSelected(tag) }">
										<view class="scg-thumb-inner">
											<image v-if="tag.icon && !iconErrorMap[tag.id]" :src="tag.icon" mode="aspectFill"
												class="scg-thumb-img" lazy-load @error="handleIconError(tag)"></image>
											<!-- 无图标 / 图标加载失败：用名称首字占位，避免出现空白方块 -->
											<view v-else class="scg-thumb-empty">
												<text class="scg-thumb-empty-text">{{ tag.shortName }}</text>
											</view>
										</view>
										<!-- 勾选徽标固定在图标右上角（图2 要求的选中标识） -->
										<view v-if="isSelected(tag)" class="scg-check">
											<u-icon name="checkbox-mark" color="#ffffff" size="16"></u-icon>
										</view>
									</view>
									<text class="scg-tag-name">{{ tag.name }}</text>
								</view>
							</view>

							<view v-else class="scg-state">
								<u-icon name="file-text" size="72" color="#d8d8d8"></u-icon>
								<text class="scg-state-text">该分类下暂无标签</text>
							</view>
						</block>

						<!-- 完全没有任何分类 -->
						<view v-else class="scg-state">
							<u-icon name="file-text" size="80" color="#d8d8d8"></u-icon>
							<text class="scg-state-text">暂无可选标签</text>
						</view>
					</scroll-view>
				</view>

				<!-- 底部操作栏：已选数量 + 取消 / 确定 -->
				<view class="scg-footer">
					<view class="scg-count">已选择 {{ selected.length }} 项</view>
					<view class="scg-actions">
						<u-button class="scg-btn" shape="circle" @click="handleCancel">取消</u-button>
						<u-button class="scg-btn" shape="circle" type="primary" @click="handleConfirm">确定</u-button>
					</view>
				</view>
				<view class="scg-safe-bottom"></view>
			</view>
		</u-popup>
	</view>
</template>

<script>
	import { uploadUrl } from '@/utils/BaseUrl.js';
	import { normalizeImageUrl, getListThumbUrl } from '@/utils/imageUrl.js';

	// 「未分类」分组的固定 id：只用于左侧按钮的 key 与分组定位，不会进入筛选参数
	const UNCLASSIFIED_GROUP_ID = 'unclassified';

	export default {
		name: 'SelectCategoryGridDialog',
		props: {
			// 分类数据：可以是「一级分类 + children」的树，也可以是平铺的二级分类列表
			dataList: {
				type: Array,
				default: () => []
			},
			// 仅平铺模式需要：一级分类列表（用来生成左侧按钮与分组名）
			level1List: {
				type: Array,
				default: () => []
			},
			// 弹窗标题，默认沿用旧文案
			title: {
				type: String,
				default: '选择标签分类'
			},
			/**
			 * 【2026-10-29 新增｜禁止兜底请求】
			 *
			 * 背景：本组件在 dataList 为空时会兜底请求 `/product/category/level/1` 与
			 * `/level/2`，而这两个接口后端按 **token 里的登录用户** 查询。
			 * 于是"店铺自己没有任何标签"的场景（例如店铺 A 的分类数=0）会把**登录账号自己**的
			 * 几百上千个标签填进来，看起来像"取到了别人的标签"，实际是"拿错了数据源"。
			 *
			 * 传 false：不发起兜底请求，dataList 为空就渲染空态（"暂无标签"）。
			 * 默认 true，保持时间组页/批量页等"筛自己商品"的老调用方行为不变。
			 */
			fallbackEnabled: {
				type: Boolean,
				default: true
			}
		},
		data() {
			return {
				uploadsrc: uploadUrl,
				show: false,
				// open() 的 Promise resolve，确认/取消时各调用一次后置空
				resolve: null,
				// 兜底请求（/level/1 + /level/2）进行中
				loading: false,
				// 归一化后的分组：[{ id, name, tags: [{ id, name, icon, shortName }] }]
				groups: [],
				// 当前选中的左侧分类下标
				activeIndex: 0,
				// 已选标签：[{ categoryId, id, categoryName }]
				selected: [],
				// 打开弹窗时的已选快照：取消时原样返回，保证「取消 = 不改变上层筛选条件」
				originalSelected: [],
				// 右侧面板 scroll-top：切换分类时用 0/1 交替强制回到顶部
				panelScrollTop: 0,
				// 图标加载失败的标签 id 集合（key 为 String(id)），失败后展示首字占位
				iconErrorMap: {},
				// 兜底请求只发起一次，避免重复打开弹窗时反复打接口
				fallbackRequested: false
			};
		},
		computed: {
			/**
			 * 当前左侧选中的分组。
			 * activeIndex 可能因数据刷新越界（例如店铺分类被删），这里做一次夹取，避免右侧空白。
			 */
			activeGroup() {
				if (!this.groups.length) return null;
				const index = Math.min(Math.max(this.activeIndex, 0), this.groups.length - 1);
				return this.groups[index];
			},
			/**
			 * 已选 id 的映射表，供 isSelected / 计数使用。
			 * 用对象映射而不是数组 find，避免标签多时每帧 O(n*m) 比较。
			 */
			selectedIdMap() {
				const map = {};
				this.selected.forEach((item) => {
					const id = this.resolveItemId(item);
					if (id !== null) map[String(id)] = true;
				});
				return map;
			}
		},
		watch: {
			/**
			 * 父级分类树可能是异步到达的（先打开弹窗、后拿到接口数据），
			 * 这里跟着重建分组，并尽量保持用户当前停留的分类。
			 * 外部数据被清空（例如切换店铺）时清掉分组，并允许下次打开重新走兜底接口。
			 */
			dataList(newVal) {
				if (!Array.isArray(newVal) || newVal.length === 0) {
					this.groups = [];
					this.activeIndex = 0;
					this.fallbackRequested = false;
					return;
				}
				this.rebuildGroups();
			}
		},
		methods: {
			/**
			 * 打开弹窗（与旧 SelectCategoryDialog 的调用方式保持一致）
			 * @param {Array} currentSelected 当前已选中的标签列表（元素含 categoryId/id）
			 * @returns {Promise<Array>} 确定 -> 新选择；取消/关闭 -> 打开时的原选择
			 */
			open(currentSelected = []) {
				return new Promise((resolve) => {
					this.resolve = resolve;
					this.selected = this.normalizeSelected(currentSelected);
					this.originalSelected = this.normalizeSelected(currentSelected);
					this.iconErrorMap = {};
					this.panelScrollTop = 0;
					this.show = true;
					// 没有外部数据时才发兜底请求；外部传了树则直接渲染，少一次网络往返
					this.ensureData();
				});
			},

			/**
			 * 归一化「已选」数据：
			 * 历史数据里可能只有 categoryId、也可能只有 id，统一成 { categoryId, id, categoryName }。
			 * 没有 id 的脏数据直接丢弃，避免上层拼筛选参数时出现 undefined。
			 */
			normalizeSelected(list) {
				if (!Array.isArray(list)) return [];
				return list
					.map((item) => {
						const id = this.resolveItemId(item);
						if (id === null) return null;
						return {
							categoryId: id,
							id,
							categoryName: (item && (item.categoryName || item.name)) || ''
						};
					})
					.filter(Boolean);
			},

			/**
			 * 取分类/标签的 id：兼容 categoryId / id 两种字段
			 * @returns {Number|String|null} 取不到时返回 null
			 */
			resolveItemId(item) {
				if (!item || typeof item !== 'object') return null;
				if (item.categoryId !== undefined && item.categoryId !== null && item.categoryId !== '') return item.categoryId;
				if (item.id !== undefined && item.id !== null && item.id !== '') return item.id;
				return null;
			},

			/**
			 * 取分类名称：兼容 categoryName / name / title 三种字段
			 */
			resolveName(item) {
				if (!item || typeof item !== 'object') return '未命名';
				return item.categoryName || item.name || item.title || '未命名';
			},

			/**
			 * 确保有数据可渲染：外部数据为空时才走兜底接口
			 *
			 * 【2026-10-29 变更】新增 fallbackEnabled 开关：为 false 时**不请求**兜底接口。
			 * 原因：兜底接口 /level/1、/level/2 在后端按 token 的登录用户查询，
			 * 用在"浏览别人店铺"的场景会显示登录者自己的标签（看起来像串数据）。
			 * 因此带店铺上下文的调用方会传 false，此时保持空态即可（空就是空）。
			 */
			async ensureData() {
				this.rebuildGroups();
				if (this.groups.length > 0) return;
				if (!this.fallbackEnabled) return;
				if (this.loading || this.fallbackRequested) return;

				this.loading = true;
				this.fallbackRequested = true;
				try {
					const [level1Res, level2Res] = await Promise.all([
						this.$get('/product/category/level/1', {}, { showLoading: false, showError: false }),
						this.$get('/product/category/level/2', {}, { showLoading: false, showError: false })
					]);
					const level1List = this.pickList(level1Res);
					const level2List = this.pickList(level2Res);
					this.groups = this.buildGroups(level2List, level1List);
					this.activeIndex = this.resolveActiveIndex(this.groups, null);
				} catch (error) {
					console.warn('[标签分类] 兜底加载失败:', error);
					this.groups = [];
				} finally {
					this.loading = false;
				}
			},

			/**
			 * 从接口返回里取数组：兼容 data 直接是数组，以及 data.list / data.records 包装
			 */
			pickList(res) {
				if (!res) return [];
				const data = res.data !== undefined ? res.data : res;
				if (Array.isArray(data)) return data;
				if (data && Array.isArray(data.list)) return data.list;
				if (data && Array.isArray(data.records)) return data.records;
				return [];
			},

			/**
			 * 重建左侧分组（保留当前停留的分类）
			 */
			rebuildGroups() {
				const prevId = this.activeGroup ? this.activeGroup.id : null;
				const groups = this.buildGroups(this.dataList, this.level1List);
				this.groups = groups;
				this.activeIndex = this.resolveActiveIndex(groups, prevId);
			},

			/**
			 * 决定默认选中哪个左侧分类：
			 * 优先沿用上次停留的分组；否则选第一个「有标签」的分组，
			 * 避免一打开弹窗就落在一个空的分类上（例如只有一级分类没有二级标签）。
			 */
			resolveActiveIndex(groups, prevId) {
				if (!Array.isArray(groups) || groups.length === 0) return 0;
				if (prevId !== null && prevId !== undefined) {
					const index = groups.findIndex((group) => String(group.id) === String(prevId));
					if (index > -1) return index;
				}
				const firstWithTags = groups.findIndex((group) => group.tags && group.tags.length > 0);
				return firstWithTags > -1 ? firstWithTags : 0;
			},

			/**
			 * 把外部数据归一化成左侧分组。
			 * 支持两种形态：
			 *   1. 树：一级分类对象带 children（店铺分类树 /product/category/{userId}/tree）
			 *   2. 平铺：二级分类列表 + 一级分类列表（旧接口 /level/2 + /level/1）
			 * 说明：后端实体 ProductCategory 的 children 可能被序列化成空数组，
			 *      所以「是否树」不能只看有没有 children 字段，必须看是否有非空 children 或 level=1。
			 */
			buildGroups(rawList, rawLevel1) {
				const list = Array.isArray(rawList) ? rawList : [];
				if (list.length === 0) return [];

				const hasTreeChildren = list.some(
					(item) => item && Array.isArray(item.children) && item.children.length > 0
				);
				const allLevelOne = list.every((item) => item && Number(item.level) === 1);
				const treeMode = hasTreeChildren || allLevelOne;

				if (treeMode) {
					const groups = [];
					const orphans = [];
					list.forEach((item) => {
						if (!item || typeof item !== 'object') return;
						const children = Array.isArray(item.children) ? item.children : [];
						const isLevelOne = Number(item.level) === 1 || children.length > 0;
						if (isLevelOne) {
							// 一级分类即使没有二级标签也保留按钮，点进去给「暂无标签」提示，保持与店铺分类页一致
							groups.push({
								id: item.id,
								name: this.resolveName(item),
								tags: children.map((child) => this.normalizeTag(child))
							});
							return;
						}
						// 没挂一级的二级分类（parentId = 0）归入「未分类」
						if (Number(item.parentId) === 0) orphans.push(this.normalizeTag(item));
					});
					if (orphans.length > 0) {
						groups.push({ id: UNCLASSIFIED_GROUP_ID, name: '未分类', tags: orphans });
					}
					return groups;
				}

				// 平铺模式：先按一级分类建组，再把二级按 parentId 塞进去
				const level1List = Array.isArray(rawLevel1) ? rawLevel1 : [];
				if (level1List.length === 0) {
					// 连一级分类都没有：退化成单组「全部标签」，至少保证标签可选
					return [
						{
							id: 'all',
							name: '全部标签',
							tags: list.map((item) => this.normalizeTag(item))
						}
					];
				}

				const groups = level1List.map((item) => ({
					id: item.id,
					name: this.resolveName(item),
					tags: []
				}));
				const groupMap = {};
				groups.forEach((group) => {
					groupMap[String(group.id)] = group;
				});

				const orphans = [];
				list.forEach((item) => {
					const tag = this.normalizeTag(item);
					const group = groupMap[String(item && item.parentId)];
					if (group) {
						group.tags.push(tag);
					} else {
						orphans.push(tag);
					}
				});
				if (orphans.length > 0) {
					groups.push({ id: UNCLASSIFIED_GROUP_ID, name: '未分类', tags: orphans });
				}
				return groups;
			},

			/**
			 * 归一化单个标签：id / 名称 / 图标地址 / 占位首字
			 * 图标地址统一走 normalizeImageUrl，兼容 "/uploads/xxx"、相对路径、外链等历史写法。
			 */
			normalizeTag(item) {
				const category = item && typeof item === 'object' ? item : {};
				const id = this.resolveItemId(category);
				const name = this.resolveName(category);
				const rawIcon = category.categoryIcon
					? normalizeImageUrl(category.categoryIcon, this.uploadsrc)
					: '';
				return {
					id,
					name,
					// 列表缩略图：宽度 240 足够 3 列小图，减少小程序端下载体积
					icon: rawIcon ? getListThumbUrl(rawIcon, this.uploadsrc, 240) : '',
					shortName: name ? String(name).slice(0, 1) : '标'
				};
			},

			/**
			 * 判断标签是否已选中
			 */
			isSelected(tag) {
				if (!tag || tag.id === null || tag.id === undefined) return false;
				return !!this.selectedIdMap[String(tag.id)];
			},

			/**
			 * 统计某个分组下已选了多少个标签（左侧按钮角标）
			 */
			groupSelectedCount(group) {
				if (!group || !Array.isArray(group.tags) || group.tags.length === 0) return 0;
				let count = 0;
				group.tags.forEach((tag) => {
					if (tag.id !== null && tag.id !== undefined && this.selectedIdMap[String(tag.id)]) count += 1;
				});
				return count;
			},

			/**
			 * 切换左侧分类：只改右侧展示内容，不动已选集合（多选可跨分类）
			 */
			handleSwitchGroup(index) {
				if (index === this.activeIndex) return;
				this.activeIndex = index;
				this.resetPanelScroll();
			},

			/**
			 * 右侧面板回到顶部。
			 * scroll-view 的 scroll-top 只在值变化时生效，用 0/1 交替触发。
			 */
			resetPanelScroll() {
				this.panelScrollTop = this.panelScrollTop === 0 ? 1 : 0;
			},

			/**
			 * 点击标签：已选 -> 取消；未选 -> 加入已选
			 * 加入时补齐 categoryId/id/categoryName，保证上层筛选参数口径不变。
			 */
			toggleTag(tag) {
				if (!tag || tag.id === null || tag.id === undefined) return;
				const index = this.selected.findIndex(
					(item) => String(this.resolveItemId(item)) === String(tag.id)
				);
				if (index > -1) {
					this.selected.splice(index, 1);
					return;
				}
				this.selected.push({
					categoryId: tag.id,
					id: tag.id,
					categoryName: tag.name
				});
			},

			/**
			 * 图标加载失败：标记后改用首字占位，避免一直显示裂图
			 */
			handleIconError(tag) {
				if (!tag || tag.id === null || tag.id === undefined) return;
				if (this.iconErrorMap[tag.id]) return;
				this.$set(this.iconErrorMap, tag.id, true);
			},

			/**
			 * 确定：把选择结果回传给调用方
			 */
			handleConfirm() {
				this.show = false;
				if (this.resolve) {
					this.resolve(this.selected);
					this.resolve = null;
				}
			},

			/**
			 * 取消 / 点遮罩 / 点关闭图标：原样返回打开时的选择，保证上层筛选条件不变
			 */
			handleCancel() {
				this.show = false;
				if (this.resolve) {
					this.resolve(this.originalSelected);
					this.resolve = null;
				}
			}
		}
	};
</script>

<style lang="scss" scoped>
	.scg-dialog {
		// 用 vh 而不是 100%：u-popup 的插槽被包在 scroll-view 里，
		// 百分比高度在部分小程序内核下会塌陷，固定 80vh 与弹窗 length="80%" 对齐。
		height: 80vh;
		display: flex;
		flex-direction: column;
		background-color: #ffffff;
		border-radius: 24rpx 24rpx 0 0;
		overflow: hidden;
	}

	.scg-title {
		flex-shrink: 0;
		padding: 32rpx 90rpx 24rpx;
		font-size: 34rpx;
		font-weight: 600;
		color: #1a1a1a;
		text-align: center;
	}

	.scg-body {
		flex: 1;
		min-height: 0;
		display: flex;
		overflow: hidden;
	}

	/* 左侧一级分类按钮列：灰底，选中项白底 + 蓝色竖条 */
	.scg-nav {
		width: 184rpx;
		height: 100%;
		flex-shrink: 0;
		background-color: #f5f5f7;
		box-sizing: border-box;
		padding: 8rpx 0;
	}

	.scg-nav-item {
		position: relative;
		display: flex;
		align-items: center;
		justify-content: center;
		padding: 26rpx 16rpx;
		box-sizing: border-box;
	}

	.scg-nav-bar {
		position: absolute;
		left: 0;
		top: 50%;
		width: 6rpx;
		height: 36rpx;
		margin-top: -18rpx;
		border-radius: 0 6rpx 6rpx 0;
		background-color: transparent;
	}

	.scg-nav-text {
		font-size: 24rpx;
		line-height: 1.35;
		color: #666666;
		text-align: center;
		word-break: break-all;
	}

	.scg-nav-item--active {
		background-color: #ffffff;

		.scg-nav-bar {
			background-color: #3475f5;
		}

		.scg-nav-text {
			color: #1a1a1a;
			font-weight: 600;
		}
	}

	.scg-nav-badge {
		position: absolute;
		top: 8rpx;
		right: 8rpx;
		min-width: 28rpx;
		height: 28rpx;
		padding: 0 6rpx;
		box-sizing: border-box;
		border-radius: 14rpx;
		background-color: #3475f5;
		color: #ffffff;
		font-size: 18rpx;
		line-height: 28rpx;
		text-align: center;
	}

	/* 右侧标签区 */
	.scg-panel {
		flex: 1;
		height: 100%;
		box-sizing: border-box;
		padding: 0 20rpx;
	}

	.scg-panel-head {
		display: flex;
		align-items: center;
		padding: 24rpx 4rpx 20rpx;
	}

	.scg-panel-bar {
		width: 6rpx;
		height: 30rpx;
		margin-right: 12rpx;
		border-radius: 6rpx;
		background-color: #3475f5;
		flex-shrink: 0;
	}

	.scg-panel-title {
		flex: 1;
		font-size: 28rpx;
		font-weight: 600;
		color: #1a1a1a;
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
	}

	.scg-panel-count {
		margin-left: 12rpx;
		font-size: 22rpx;
		color: #999999;
		flex-shrink: 0;
	}

	.scg-grid {
		display: grid;
		grid-template-columns: repeat(3, 1fr);
		gap: 26rpx 16rpx;
		padding-bottom: 24rpx;
	}

	.scg-tag {
		display: flex;
		flex-direction: column;
		align-items: center;
		min-width: 0;
	}

	/* 外层不裁剪：勾选徽标要压到图标右上角外侧 */
	.scg-thumb {
		position: relative;
		width: 100%;
	}

	.scg-thumb-inner {
		position: relative;
		width: 100%;
		padding-top: 100%;
		border-radius: 18rpx;
		overflow: hidden;
		background-color: #f6f6f7;
	}

	.scg-thumb-img {
		position: absolute;
		left: 0;
		top: 0;
		width: 100%;
		height: 100%;
	}

	.scg-thumb-empty {
		position: absolute;
		left: 0;
		top: 0;
		right: 0;
		bottom: 0;
		display: flex;
		align-items: center;
		justify-content: center;
	}

	.scg-thumb-empty-text {
		font-size: 36rpx;
		font-weight: 600;
		color: #c0c4cc;
	}

	/* 选中态：图标内描边 + 勾选徽标 */
	.scg-thumb--selected .scg-thumb-inner {
		box-shadow: inset 0 0 0 4rpx #3475f5;
	}

	.scg-check {
		position: absolute;
		top: -8rpx;
		right: -8rpx;
		width: 38rpx;
		height: 38rpx;
		box-sizing: border-box;
		border-radius: 50%;
		border: 4rpx solid #ffffff;
		background-color: #3475f5;
		display: flex;
		align-items: center;
		justify-content: center;
		box-shadow: 0 2rpx 8rpx rgba(52, 117, 245, 0.35);
	}

	.scg-tag-name {
		margin-top: 12rpx;
		max-width: 100%;
		font-size: 22rpx;
		line-height: 1.3;
		color: #666666;
		text-align: center;
		word-break: break-all;
		overflow: hidden;
		text-overflow: ellipsis;
		display: -webkit-box;
		-webkit-box-orient: vertical;
		-webkit-line-clamp: 2;
	}

	.scg-state {
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		padding: 120rpx 0;
	}

	.scg-state-text {
		margin-top: 18rpx;
		font-size: 26rpx;
		color: #999999;
	}

	.scg-footer {
		flex-shrink: 0;
		padding: 18rpx 30rpx 14rpx;
		border-top: 1rpx solid #f2f2f2;
		background-color: #ffffff;
	}

	.scg-count {
		margin-bottom: 16rpx;
		font-size: 24rpx;
		color: #666666;
		text-align: center;
	}

	.scg-actions {
		display: flex;
		gap: 20rpx;

		.scg-btn {
			flex: 1;
		}
	}

	.scg-safe-bottom {
		flex-shrink: 0;
		height: env(safe-area-inset-bottom);
		background-color: #ffffff;
	}
</style>
