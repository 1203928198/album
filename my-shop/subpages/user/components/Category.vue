<template>
	<view class="Category" :class="[{ 'not-left': userId }, { 'only-level2': hasOnlyLevel2 }]">
		<template v-if="hasCategories">
			<template v-if="hasOnlyLevel2">
				<scroll-view class="level2-only-container" scroll-y :enhanced="true" :show-scrollbar="false">
					<view class="level2-only-list">
						<view v-for="item in allLevel2Categories" :key="item.id" class="level2-only-item"
							@click="clickLevel2Item(item)">
							<view class="category-thumb">
								<image v-if="item._categoryIconOriginalUrl" :src="getCategoryIconUrl(item)"
									mode="aspectFill" lazy-load :data-key="item._categoryIconKey"
									@error="handleCategoryIconError" />
							</view>
							<view class="level2-only-title">{{ item.categoryName }}</view>
						</view>
					</view>
				</scroll-view>
			</template>
			<template v-else>
				<view class="categories">
					<scroll-view class="right" scroll-y v-if="hasRightCategories"
						:scroll-into-view="navScrollToId" scroll-with-animation :show-scrollbar="false">
						<view class="list">
							<view v-for="(item, index) in allLevel1Categories" :key="item.id" class="item"
								:id="'nav-' + item.id"
								:class="{ active: activeRight == index }" @tap="activeRightFun(index, item)">
								<view class="bg"></view>
								<text class="name">{{ item.categoryName }}</text>
							</view>
							<view class="item" id="nav-unclassified"
								:class="{ active: activeRight == allLevel1Categories.length }"
								@tap="activeRightFun(allLevel1Categories.length, { id: 'unclassified', categoryName: '未分类' })">
								<view class="bg"></view>
								<text class="name">未分类</text>
							</view>
						</view>
					</scroll-view>

					<!-- 右侧内容滚动时左侧导航高亮跟随：@scroll 里按各分组实测偏移量判断当前分组 -->
					<scroll-view class="left category-content-scroll" scroll-y :scroll-into-view="scrollToId"
						:show-scrollbar="false" @scroll="onContentScroll">
						<view v-for="level1Item in level1CategoriesWithChildren" :key="level1Item.id"
							class="level1-section cat-anchor" :id="'level1-' + level1Item.id">
							<view class="level1-title" @click="clickLevel1Item(level1Item)">{{ level1Item.categoryName }} ></view>
							<view class="level2-list">
								<view v-for="level2Item in level1Item.children" :key="level2Item.id" class="level2-item"
									@click="clickLevel2Item(level2Item)">
									<view class="category-thumb">
										<image v-if="level2Item._categoryIconOriginalUrl" :src="getCategoryIconUrl(level2Item)"
											mode="aspectFill" lazy-load :data-key="level2Item._categoryIconKey"
											@error="handleCategoryIconError" />
									</view>
									<view class="level2-title">{{ level2Item.categoryName }}</view>
								</view>
							</view>
						</view>

						<view v-for="emptyLevel1Item in emptyLevel1Categories" :key="emptyLevel1Item.id"
							class="level1-section cat-anchor" :id="'level1-' + emptyLevel1Item.id">
							<view class="level1-title">{{ emptyLevel1Item.categoryName }}</view>
							<view class="empty-tip">
								<text>暂无二级分类</text>
							</view>
						</view>

						<!-- 未分类区域：只显示未设置一级标签的二级分类 -->
						<view class="independent-section cat-anchor" id="level1-unclassified"
							v-if="independentLevel2Categories.length > 0">
							<view class="level1-title">未分类</view>
							<view class="level2-list">
								<view v-for="item in independentLevel2Categories" :key="item.id" class="level2-item"
									@click="clickLevel2Item(item)">
									<view class="category-thumb">
										<image v-if="item._categoryIconOriginalUrl" :src="getCategoryIconUrl(item)"
											mode="aspectFill" lazy-load :data-key="item._categoryIconKey"
											@error="handleCategoryIconError" />
									</view>
									<view class="level2-title">{{ item.categoryName }}</view>
								</view>
							</view>
						</view>
					</scroll-view>
				</view>
			</template>
		</template>
		<template v-else-if="loading">
			<view class="category-loading-skeleton">
				<view class="skeleton-row" v-for="i in 8" :key="i"></view>
			</view>
		</template>
		<template v-else>
			<view class="empty-container">
				<view class="empty-content">
					<view class="empty-icon">📄</view>
					<view class="empty-text">暂无数据</view>
				</view>
			</view>
		</template>
	</view>
</template>

<script>
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	import {
		normalizeImageUrl,
		getListThumbUrl
	} from '@/utils/imageUrl.js';
	import {
		isShareShopSession,
		getShareShopLink,
		getShareShopUserId
		// 【2026-10-23】H5 不再使用 buildShareShopUrl：该函数会自动补会话里的旧 shopLink/from=share，
		// 是"分类页串店"的根源。H5 改用自建的 buildProductListUrl() 精确控制查询串。
	} from '@/utils/shareShopSession.js';
	// 【2026-10-29｜平台范围收窄（仅 Web）】小程序 / APP 的跳转必须与 2026-10-23 改动之前逐字一致，
	// 旧口径用的正是 buildShareShopUrl + isShareShopSession() 自动补 shopLink。
	// 因此只在非 H5 产物里把该函数导入回来（H5 侧继续保持"不使用它"的决定）。
	// #ifndef H5
	import { buildShareShopUrl } from '@/utils/shareShopSession.js';
	// #endif
	export default {
		props: {
			categoryList: {
				type: Array,
				default: () => []
			},
			userId: {
				type: [String, Number],
				default: ''
			},
			loading: {
				type: Boolean,
				default: false
			}
		},
		data() {
			return {
				uploadsrc: uploadUrl,
				activeRight: 0,
				scrollToId: '',
				// 左侧导航自身的 scroll-into-view：右侧滚动联动时让高亮项保持可见
				navScrollToId: '',
				// 右侧内容各分组相对滚动容器顶部的偏移量，用于滚动时反推当前分组
				sectionOffsets: [],
				contentScrollTop: 0,
				allLevel1Categories: [],
				level1CategoriesWithChildren: [],
				emptyLevel1Categories: [],
				independentLevel2Categories: [],
				// 当前 hasOnlyLevel2 固定为 false，保留空数组仅兼容模板分支，避免再次复制整棵二级分类树。
				allLevel2Categories: [],
				categoryIconFallbackKeys: {}
			};
		},
		computed: {
			hasCategories() {
				return this.categoryList && this.categoryList.length > 0;
			},
			hasRightCategories() {
				return true;
			},
			hasOnlyLevel2() {
				// 即使只有二级分类，也使用原有的左右分类树，避免切换成大图卡片布局。
				return false;
			}
		},
		watch: {
			categoryList: {
				immediate: true,
				handler(newVal) {
					this.processCategories(newVal);
					// 分类树变化后布局高度会变，重新测量分组偏移量
					this.$nextTick(() => {
						this.measureSections();
						setTimeout(() => this.measureSections(), 300);
					});
				}
			}
		},
		mounted() {
			// 弹窗首次打开时组件可能仍处于隐藏状态（高度为 0），滚动时会按需再测量
			this.$nextTick(() => this.measureSections());
		},
		created() {
			// 非响应式实例标记：点击左侧导航触发的程序化滚动期间，暂停右侧滚动反推高亮
			this._spyLocked = false;
			this._spyUnlockTimer = null;
		},
		methods: {
			/**
			 * 右侧内容区里各分组与左侧导航项的对应关系。
			 *
			 * <p>左侧导航按一级分类原始顺序排列（含无二级分类的项），
			 * 右侧内容却是「有二级分类的一级 → 无二级分类的一级 → 未分类」，
			 * 两边顺序不一致，必须按 id 映射回导航下标，不能直接用内容下标当高亮下标。</p>
			 */
			buildContentSections() {
				const navIndexById = {};
				this.allLevel1Categories.forEach((item, index) => {
					navIndexById[String(item.id)] = index;
				});
				const sections = [];
				const pushSection = (item) => {
					const navIndex = navIndexById[String(item.id)];
					if (navIndex === undefined) return;
					sections.push({ id: 'level1-' + item.id, navIndex });
				};
				this.level1CategoriesWithChildren.forEach(pushSection);
				this.emptyLevel1Categories.forEach(pushSection);
				if (this.independentLevel2Categories.length > 0) {
					sections.push({ id: 'level1-unclassified', navIndex: this.allLevel1Categories.length });
				}
				return sections;
			},

			/** 测量右侧各分组相对滚动容器顶部的偏移量，供滚动时反推当前分组 */
			measureSections() {
				const sections = this.buildContentSections();
				if (!sections.length) {
					this.sectionOffsets = [];
					return;
				}
				const query = uni.createSelectorQuery().in(this);
				query.select('.category-content-scroll').boundingClientRect();
				query.selectAll('.cat-anchor').boundingClientRect();
				query.exec((res) => {
					const container = res && res[0];
					const rects = (res && res[1]) || [];
					// 弹窗未展开时高度为 0，此时测量结果不可用，等滚动时按需再测
					if (!container || !container.height || !rects.length) return;
					const scrollTop = this.contentScrollTop || 0;
					const offsets = [];
					for (let i = 0; i < sections.length && i < rects.length; i++) {
						const rect = rects[i];
						if (!rect) continue;
						offsets.push({ top: rect.top - container.top + scrollTop, navIndex: sections[i].navIndex });
					}
					this.sectionOffsets = offsets;
				});
			},

			/** 右侧内容滚动：按分组偏移量切换左侧高亮，并让左侧导航滚到可见位置 */
			onContentScroll(e) {
				const scrollTop = Math.max(0, Number(e && e.detail && e.detail.scrollTop) || 0);
				this.contentScrollTop = scrollTop;
				// 点击左侧导航触发的程序化滚动期间不反推高亮，避免动画过程来回跳
				if (this._spyLocked) return;
				const offsets = this.sectionOffsets;
				if (!offsets.length) {
					this.measureSections();
					return;
				}
				let current = 0;
				for (let i = 0; i < offsets.length; i++) {
					if (offsets[i].top <= scrollTop + 8) {
						current = i;
					} else {
						break;
					}
				}
				const navIndex = offsets[current] ? offsets[current].navIndex : 0;
				if (navIndex === this.activeRight) return;
				this.activeRight = navIndex;
				this.syncNavScroll(navIndex);
			},

			/** 让左侧导航里当前高亮的项滚动到可视区域（scroll-into-view 同值不会重复触发，需先清空） */
			syncNavScroll(navIndex) {
				const target = navIndex === this.allLevel1Categories.length
					? 'nav-unclassified'
					: (this.allLevel1Categories[navIndex] ? 'nav-' + this.allLevel1Categories[navIndex].id : '');
				if (!target) return;
				this.navScrollToId = '';
				this.$nextTick(() => {
					this.navScrollToId = target;
					setTimeout(() => {
						this.navScrollToId = '';
					}, 300);
				});
			},

			prepareCategoryItem(item, key) {
				const category = item && typeof item === 'object' ? { ...item } : {};
				const originalUrl = category.categoryIcon
					? normalizeImageUrl(category.categoryIcon, this.uploadsrc)
					: '';
				category._categoryIconKey = `category-${category.id || key}`;
				category._categoryIconOriginalUrl = originalUrl;
				category._categoryIconThumbUrl = originalUrl
					? getListThumbUrl(originalUrl, this.uploadsrc, 240)
					: '';
				if (Array.isArray(category.children)) {
					category.children = category.children.map((child, index) =>
						this.prepareCategoryItem(child, `${key}-${index}`)
					);
				}
				return category;
			},

			getCategoryIconUrl(item) {
				if (!item) return '';
				return this.categoryIconFallbackKeys[item._categoryIconKey]
					? item._categoryIconOriginalUrl
					: (item._categoryIconThumbUrl || item._categoryIconOriginalUrl || '');
			},

			handleCategoryIconError(e) {
				const key = e && e.currentTarget && e.currentTarget.dataset
					? e.currentTarget.dataset.key
					: '';
				if (!key || this.categoryIconFallbackKeys[key]) return;
				this.$set(this.categoryIconFallbackKeys, key, true);
			},

			processCategories(categories) {
				if (!categories || categories.length === 0) {
					this.allLevel1Categories = [];
					this.level1CategoriesWithChildren = [];
					this.emptyLevel1Categories = [];
					this.independentLevel2Categories = [];
					this.allLevel2Categories = [];
					return;
				}

				this.categoryIconFallbackKeys = {};
				const normalizedCategories = categories.map((item, index) => this.prepareCategoryItem(item, index));
				const allLevel1Categories = [];
				const level1CategoriesWithChildren = [];
				const emptyLevel1Categories = [];
				const independentLevel2Categories = [];

				for (let i = 0; i < normalizedCategories.length; i++) {
					const item = normalizedCategories[i];
					const level = Number(item && item.level);
					if (level === 1) {
						// 左侧导航只需要 id 和名称；不要把 children 再序列化一份。
						allLevel1Categories.push({
							id: item.id,
							categoryName: item.categoryName,
						});
						if (item.children && item.children.length > 0) {
							level1CategoriesWithChildren.push(item);
						} else {
							emptyLevel1Categories.push({
								id: item.id,
								categoryName: item.categoryName,
							});
						}
						continue;
					}
					if (level === 2 && Number(item.parentId) === 0) {
						independentLevel2Categories.push(item);
					}
				}

				this.allLevel1Categories = allLevel1Categories;
				this.level1CategoriesWithChildren = level1CategoriesWithChildren;
				this.emptyLevel1Categories = emptyLevel1Categories;
				this.independentLevel2Categories = independentLevel2Categories;
				this.allLevel2Categories = [];
			},

			activeRightFun(index, item) {
				this.activeRight = index;
				if (item.id === 'unclassified') {
					this.scrollToId = 'level1-unclassified';
				} else {
					this.scrollToId = 'level1-' + item.id;
				}
				// 程序化滚动期间锁定滚动反推，避免动画途中高亮被中间分组抢走
				this._spyLocked = true;
				clearTimeout(this._spyUnlockTimer);
				this._spyUnlockTimer = setTimeout(() => {
					this._spyLocked = false;
					// 滚动结束后按真实位置校准一次，保持左右一致
					this.measureSections();
				}, 420);
				setTimeout(() => {
					this.scrollToId = '';
				}, 300);
			},

			/**
			 * 【新增 2026-10-23｜需求三-9 串店修复】跳转分类页时是否要把 shopLink 带过去。
			 *
			 * <p><b>问题</b>：原先只判断 {@code isShareShopSession()}（本地是否存过分享会话），
			 * 只要存过就无条件把 {@code getShareShopLink()} 塞进 URL。而分享会话是<b>跨店铺长期存在</b>的，
			 * 于是浏览别家店铺的分类时，URL 里会带上"上一次访问过的那家店"的 shopLink
			 * （实测日志：{@code shopLink=a31485i8} 配 {@code userId=1467}，两家不同的店），
			 * 导致分类页的商品、门头、分享全部查成那家店。</p>
			 *
			 * <p><b>口径</b>：只有会话里记录的店铺 userId 与当前正在浏览的店铺 userId <b>一致</b>时才带 shopLink；
			 * 任一为空（如店主浏览自己的店、或会话里没有 userId）都不带，
			 * 让分类页走 {@code /product/user/{userId}} 口径，绝不会串店。</p>
			 *
			 * @returns {Boolean} true = 可以安全地把当前分享会话的 shopLink 传给分类页
			 */
			shouldPassShareShopLink() {
				if (!isShareShopSession()) return false;
				const link = getShareShopLink();
				if (!link) return false;
				const sessionUserId = getShareShopUserId();
				const currentShopUserId = this.userId ? String(this.userId) : '';
				// 会话没记录 userId 时无法确认归属 → 保守不带，避免串店
				if (!sessionUserId || !currentShopUserId) return false;
				return String(sessionUserId) === currentShopUserId;
			},

			/**
			 * 点击二级分类 → 宝贝列表页。
			 *
			 * 【2026-10-29｜平台范围收窄（仅 Web）】本组件被 H5 / 小程序 / APP 共用：
			 *   - H5：走 2026-10-23 的"串店"修复口径 —— buildProductListUrl() 自建查询串，
			 *         只有会话店铺与当前店铺一致时才带 shopLink（详见 buildProductListUrl / shouldPassShareShopLink）；
			 *   - 小程序 / APP：恢复 2026-10-23 改动前的原实现（isShareShopSession() + buildShareShopUrl），
			 *         保证端上行为与改前逐字一致（甲方要求本批只动 Web）。
			 */
			clickLevel2Item(item) {
				// #ifdef H5
				uni.navigateTo({
					url: this.buildProductListUrl({ id: item.id, title: item.categoryName })
				});
				// #endif
				// #ifndef H5
				const params = {
					id: item.id,
					title: item.categoryName,
					userId: this.userId || ""
				};
				if (isShareShopSession()) {
					params.shopLink = getShareShopLink();
				}
				uni.navigateTo({
					url: isShareShopSession()
						? buildShareShopUrl('/subpages/productList/productList', params)
						: `/subpages/productList/productList?id=${item.id}&title=${item.categoryName}&userId=${this.userId || ""}`,
				});
				// #endif
			},

			/**
			 * 点击一级分类 → 宝贝列表页。平台分流口径与 clickLevel2Item 完全一致。
			 */
			clickLevel1Item(item) {
				// #ifdef H5
				uni.navigateTo({
					url: this.buildProductListUrl({ category1Id: item.id, title: item.categoryName })
				});
				// #endif
				// #ifndef H5
				const params = {
					category1Id: item.id,
					title: item.categoryName,
					userId: this.userId || ""
				};
				if (isShareShopSession()) {
					params.shopLink = getShareShopLink();
				}
				uni.navigateTo({
					url: isShareShopSession()
						? buildShareShopUrl('/subpages/productList/productList', params)
						: `/subpages/productList/productList?category1Id=${item.id}&title=${item.categoryName}&userId=${this.userId || ""}`,
				});
				// #endif
			},

			/**
			 * 【新增 2026-10-23｜需求三-9 串店修复】构造"宝贝列表页"跳转地址。
			 *
			 * <p><b>为什么不用 buildShareShopUrl</b>：该函数内部（utils/shareShopSession.js:74-91）
			 * 只要本地存过分享会话，就会<b>自动</b>补上 {@code from=share} 和会话里的 {@code shopLink}，
			 * 即使调用方压根没传 —— 这正是"浏览别家店铺分类页，URL 却带着上一次访问过的
			 * 那家店 shopLink"的根源（实测日志：shopLink=a31485i8 配 userId=1467）。</p>
			 *
			 * <p>这里改为完全自建查询串：</p>
			 * <ul>
			 *   <li>始终带 {@code userId}（当前正在浏览的店铺，分类页据此请求 {@code /product/user/{userId}}）；</li>
			 *   <li>只有 {@link #shouldPassShareShopLink} 判定"会话店铺与当前店铺一致"时，
			 *       才额外带 {@code shopLink} 与 {@code from=share}（匿名访客走公开接口需要它们）。</li>
			 * </ul>
			 *
			 * @param {Object} extra 额外参数（id 或 category1Id、title）
			 * @returns {string} 完整页面路径（含查询串）
			 */
			buildProductListUrl(extra) {
				const params = {
					userId: this.userId || '',
					title: extra.title || ''
				};
				if (extra.id !== undefined) params.id = extra.id;
				if (extra.category1Id !== undefined) params.category1Id = extra.category1Id;
				if (this.shouldPassShareShopLink()) {
					params.shopLink = getShareShopLink();
					params.from = 'share';
				}
				const query = Object.keys(params)
					.filter((key) => params[key] !== undefined && params[key] !== null && params[key] !== '')
					.map((key) => `${key}=${encodeURIComponent(String(params[key]))}`)
					.join('&');
				return query
					? `/subpages/productList/productList?${query}`
					: '/subpages/productList/productList';
			},
		}
	};
</script>

<style scoped lang="scss">
	@import "@/style/empty.scss";

	.Category {
		height: 100%;
		display: flex;
		flex-direction: column;

		// 首次无缓存加载时的骨架屏，避免闪现"暂无数据"
		.category-loading-skeleton {
			flex: 1;
			padding: 30rpx 20rpx 20rpx;
			overflow: hidden;

			.skeleton-row {
				height: 118rpx;
				margin-bottom: 16rpx;
				border-radius: 12rpx;
				background: linear-gradient(90deg, #f2f3f5 25%, #e9eaec 37%, #f2f3f5 63%);
				background-size: 400% 100%;
				animation: category-skeleton-shimmer 1.4s ease infinite;
			}
		}

		@keyframes category-skeleton-shimmer {
			0% {
				background-position: 100% 50%;
			}
			100% {
				background-position: 0 50%;
			}
		}

		&.only-level2 {
			padding-top: 20rpx;

			.level2-only-container {
				flex: 1;
				min-height: 0;
				height: 100%;
				padding: 0 20rpx 20rpx;
				box-sizing: border-box;

				.level2-only-list {
					display: grid;
					grid-template-columns: repeat(4, 1fr);
					gap: 20rpx;

					.level2-only-item {
						display: flex;
						flex-direction: column;
						align-items: center;
						justify-content: flex-start;
						background: transparent;
						border-radius: 0;
						padding: 0;
						box-shadow: none;
						box-sizing: border-box;
						
						.category-thumb {
							width: 150rpx;
							height: 150rpx;
							border-radius: 20rpx;
							margin-bottom: 12rpx;
							background: #f6f6f6;
							overflow: hidden;
							display: flex;
							align-items: center;
							justify-content: center;
							
							image {
								width: 100%;
								height: 100%;
							}
						}

						.level2-only-title {
							color: #666;
							font-size: 24rpx;
							text-align: center;
							line-height: 1.3;
							overflow: hidden;
							text-overflow: ellipsis;
							display: -webkit-box;
							-webkit-box-orient: vertical;
							-webkit-line-clamp: 2;
							white-space: normal;
							word-break: break-all;
							max-width: 150rpx;
						}
					}
				}
			}
		}

		.categories {
			flex: 1;
			overflow: hidden;
			display: flex;
			gap: 20rpx;
			margin-top: 30rpx;

			.right {
				width: 176rpx;
				flex-shrink: 0;
				background-color: #f7f8fa;
				border-radius: 16rpx;
				overflow: hidden;
				padding: 8rpx 0;

				.item {
					position: relative;
					height: 112rpx;
					display: flex;
					align-items: center;
					justify-content: center;
					color: #666;
					font-size: 24rpx;
					margin: 0 12rpx;
					border-radius: 16rpx;
					transition: background-color 0.2s ease;

					.bg {
						display: none;
						position: absolute;
						right: 0;
						left: 0;
						height: 96rpx;
						top: 50%;
						transform: translateY(-50%);
						background-color: #fff;
						border-radius: 16rpx;
						box-shadow: 0 4rpx 14rpx rgba(15, 23, 42, 0.06);
					}

					.name {
						z-index: 10;
						overflow: hidden;
						text-overflow: ellipsis;
						display: -webkit-box;
						-webkit-box-orient: vertical;
						-webkit-line-clamp: 2;
						white-space: normal;
						word-break: break-all;
						text-align: center;
						line-height: 1.35;
					}

					&.active {
						.bg {
							display: block;
						}

						.name {
							color: #1f2937;
							font-weight: 700;
						}
					}
				}
			}

			.left {
				flex: 1;
				overflow: hidden;
				padding: 13rpx;

				.level1-section,
				.independent-section {
					margin-bottom: 40rpx;

					.level1-title {
						font-size: 30rpx;
						font-weight: 700;
						color: #1f2937;
						margin-bottom: 28rpx;
						padding-left: 0;
						overflow: hidden;
						text-overflow: ellipsis;
						display: -webkit-box;
						-webkit-box-orient: vertical;
						-webkit-line-clamp: 2;
						white-space: normal;
						word-break: break-all;
					}

					.level2-list {
						display: grid;
						grid-template-columns: repeat(3, 1fr);
						gap: 14rpx;

						.level2-item {
							display: flex;
							flex-direction: column;
							align-items: center;
							background: transparent;
							border-radius: 0;
							padding: 0;
							box-shadow: none;
							justify-content: flex-start;
							width: 100%;

							.category-thumb {
								width: 100%;
								height: 0;
								padding-top: 100%;
								border-radius: 24rpx;
								margin-bottom: 12rpx;
								background: #f6f6f6;
								overflow: hidden;
								display: flex;
								align-items: center;
								justify-content: center;
								position: relative;

								image {
									position: absolute;
									left: 0;
									top: 0;
									width: 100%;
									height: 100%;
								}
							}

							.level2-title {
								color: #555;
								font-size: 24rpx;
								text-align: center;
								line-height: 1.3;
								overflow: hidden;
								text-overflow: ellipsis;
								display: -webkit-box;
								-webkit-box-orient: vertical;
								-webkit-line-clamp: 2;
								white-space: normal;
								word-break: break-all;
								max-width: 100%;
							}
						}
					}

					.empty-tip {
						text-align: center;
						color: #999;
						font-size: 24rpx;
						padding: 40rpx 0;
						background: #f9f9f9;
						border-radius: 12rpx;
					}
				}
			}
		}
	}

	.Category.not-left {
		&:not(.only-level2) {
			.left .level2-list {
				grid-template-columns: repeat(3, 1fr);
			}
		}
	}
</style>