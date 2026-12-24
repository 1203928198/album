<template>
	<view class="Category" :class="[{ 'not-left': userId }, { 'only-level2': hasOnlyLevel2 }]">
		<template v-if="hasCategories">
			<template v-if="hasOnlyLevel2">
				<scroll-view scroll-y class="level2-only-container">
					<view class="level2-only-list">
						<view v-for="item in allLevel2Categories" :key="item.id" class="level2-only-item"
							@click="clickLevel2Item(item)">
							<view class="category-thumb">
								<image v-if="item.categoryIcon"
									:src="/^https?:\/\//.test(item.categoryIcon)
									    ? item.categoryIcon
									    : uploadsrc + item.categoryIcon.replace(/\/uploads\//g, '')"
									mode="aspectFill" />
							</view>
							<view class="level2-only-title">{{ item.categoryName }}</view>
						</view>
					</view>
				</scroll-view>
			</template>
			<template v-else>
				<view class="categories">
					<scroll-view class="right" scroll-y v-if="hasRightCategories">
						<view class="list">
							<view v-for="(item, index) in allLevel1Categories" :key="item.id" class="item"
								:class="{ active: activeRight == index }" @tap="activeRightFun(index, item)">
								<view class="bg"></view>
								<text class="name">{{ item.categoryName }}</text>
							</view>
							<view class="item" :class="{ active: activeRight == allLevel1Categories.length }"
								@tap="activeRightFun(allLevel1Categories.length, { id: 'unclassified', categoryName: '未分类' })">
								<view class="bg"></view>
								<text class="name">未分类</text>
							</view>
						</view>
					</scroll-view>

					<scroll-view class="left" scroll-y :scroll-into-view="scrollToId">
						<view v-for="level1Item in level1CategoriesWithChildren" :key="level1Item.id" class="level1-section"
							:id="'level1-' + level1Item.id">
							<view class="level1-title">{{ level1Item.categoryName }}</view>
							<view class="level2-list">
								<view v-for="level2Item in level1Item.children" :key="level2Item.id" class="level2-item"
									@click="clickLevel2Item(level2Item)">
									<view class="category-thumb">
										<image v-if="level2Item.categoryIcon"
											:src="/^https?:\/\//.test(level2Item.categoryIcon)
											    ? level2Item.categoryIcon
											    : uploadsrc + level2Item.categoryIcon.replace(/\/uploads\//g, '')"
											mode="aspectFill" />
									</view>
									<view class="level2-title">{{ level2Item.categoryName }}</view>
								</view>
							</view>
						</view>

						<view v-for="emptyLevel1Item in emptyLevel1Categories" :key="emptyLevel1Item.id" class="level1-section"
							:id="'level1-' + emptyLevel1Item.id">
							<view class="level1-title">{{ emptyLevel1Item.categoryName }}</view>
							<view class="empty-tip">
								<text>暂无二级分类</text>
							</view>
						</view>

						<!-- 未分类区域：只显示未设置一级标签的二级分类 -->
						<view class="independent-section" id="level1-unclassified" v-if="independentLevel2Categories.length > 0">
							<view class="level1-title">未分类</view>
							<view class="level2-list">
								<view v-for="item in independentLevel2Categories" :key="item.id" class="level2-item"
									@click="clickLevel2Item(item)">
									<view class="category-thumb">
										<image v-if="item.categoryIcon"
											:src="/^https?:\/\//.test(item.categoryIcon)
											    ? item.categoryIcon
											    : uploadsrc + item.categoryIcon.replace(/\/uploads\//g, '')"
											mode="aspectFill" />
									</view>
									<view class="level2-title">{{ item.categoryName }}</view>
								</view>
							</view>
						</view>
					</scroll-view>
				</view>
			</template>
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
			categoryListChildren: {
				type: Array,
				default: () => []
			},
			showCreate: {
				type: Boolean,
				default: false
			},
			handleCreate: {
				type: Function,
				default: () => {}
			},
			/** 为 true 时点击二级分类不向宝贝页跳转，而是向父组件抛出 pick */
			pickMode: {
				type: Boolean,
				default: false
			}
		},
		data() {
			return {
				uploadsrc: uploadUrl,
				activeRight: 0,
				scrollToId: '',
				allLevel1Categories: [],
				level1CategoriesWithChildren: [],
				emptyLevel1Categories: [],
				independentLevel2Categories: [],
				allLevel2Categories: []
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
				return this.allLevel1Categories.length === 0 && this.allLevel2Categories.length > 0;
			}
		},
		watch: {
			categoryList: {
				immediate: true,
				handler(newVal) {
					this.processCategories(newVal);
				}
			}
		},
		methods: {
			processCategories(categories) {
				if (!categories || categories.length === 0) {
					this.allLevel1Categories = [];
					this.level1CategoriesWithChildren = [];
					this.emptyLevel1Categories = [];
					this.independentLevel2Categories = [];
					this.allLevel2Categories = [];
					return;
				}

				this.allLevel1Categories = categories.filter(item => Number(item.level) === 1);
				this.level1CategoriesWithChildren = categories.filter(item => Number(item.level) === 1 && item.children && item.children.length > 0);
				this.emptyLevel1Categories = categories.filter(item => Number(item.level) === 1 && (!item.children || item.children.length === 0));
				this.independentLevel2Categories = categories.filter(item => Number(item.level) === 2 && Number(item.parentId) === 0);

				this.allLevel2Categories = [];
				this.level1CategoriesWithChildren.forEach(level1 => {
					if (level1.children) {
						this.allLevel2Categories.push(...level1.children);
					}
				});
				this.allLevel2Categories.push(...this.independentLevel2Categories);
			},

			activeRightFun(index, item) {
				this.activeRight = index;
				if (item.id === 'unclassified') {
					this.scrollToId = 'level1-unclassified';
				} else {
					this.scrollToId = 'level1-' + item.id;
				}
				setTimeout(() => {
					this.scrollToId = '';
				}, 300);
			},

			clickLevel2Item(item) {
				if (this.pickMode) {
					this.$emit('pick', item);
					return;
				}
				uni.showLoading({
					title: '加载中...',
					mask: true
				});
				uni.navigateTo({
					url: `/subpages/productList/productList?id=${item.id}&title=${item.categoryName}&userId=${this.userId || ""}`,
					complete: () => {
						uni.hideLoading();
					}
				});
			}
		}
	};
</script>

<style scoped lang="scss">
	@import "@/style/empty.scss";

	.Category {
		height: 100%;
		display: flex;
		flex-direction: column;

		&.only-level2 {
			padding-top: 20rpx;
			min-height: 0;

			.level2-only-container {
				padding: 0 20rpx;
				flex: 1;
				height: 100%;
				min-height: 0;
				overflow-y: auto;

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
							display: -webkit-box;
							-webkit-line-clamp: 2;
							-webkit-box-orient: vertical;
							overflow: hidden;
							text-overflow: ellipsis;
							max-width: 150rpx;
						}
					}
				}
			}
		}

		.categories {
			flex: 1;
			min-height: 0;
			overflow: hidden;
			display: flex;
			gap: 20rpx;
			margin-top: 30rpx;

			.right {
				width: 166rpx;
				height: 100%;
				min-height: 0;
				background-color: #f4f4f4;
				border-radius: 12rpx;
				overflow: hidden;

				.item {
					position: relative;
					height: 118rpx;
					display: flex;
					align-items: center;
					justify-content: center;
					color: #555;
					font-size: 20rpx;

					.bg {
						display: none;
						position: absolute;
						right: 0;
						left: 8rpx;
						height: 100rpx;
						top: 50%;
						transform: translateY(-50%);
						background-color: #fff;
						border-radius: 12rpx 0 0 12rpx;
					}

					.name {
						z-index: 10;
					}

					&.active {
						.bg {
							display: block;
						}
					}
				}

				.category-create-menu-item {
					.name {
						color: #333;
					}
				}
			}

			.left {
				flex: 1;
				height: 100%;
				min-height: 0;
				overflow: hidden;
				padding: 13rpx;

				.level1-section,
				.independent-section {
					margin-bottom: 40rpx;

					.level1-title {
						font-size: 28rpx;
						font-weight: bold;
						color: #333;
						margin-bottom: 30rpx;
						padding-left: 10rpx;
						border-left: 6rpx solid #007AFF;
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
							width: 60px;
							
							.category-thumb {
								width: 100%;
								height: 0;
								padding-top: 100%;
								border-radius: 20rpx;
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
								color: #666;
								font-size: 24rpx;
								text-align: center;
								line-height: 1.3;
								display: -webkit-box;
								-webkit-line-clamp: 2;
								-webkit-box-orient: vertical;
								overflow: hidden;
								text-overflow: ellipsis;
								max-width: 100%;
							}
						}

						.category-create-grid-item {
							border: 1rpx dashed rgba(0, 0, 0, 0.12);
							box-shadow: none;
							background: rgba(0, 0, 0, 0.015);
							justify-content: center;
							align-items: center;

							.category-create-plus {
								font-size: 32rpx;
								color: #999;
								line-height: 1;
							}

							.category-create-text {
								color: #999;
								font-size: 20rpx;
								margin-top: 8rpx;
							}
						}

						.category-create-grid-item--new-row {
							grid-column-start: 1;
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
