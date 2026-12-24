<template>
	<view class="page">
		<view class="custom-navbar" :style="{ paddingTop: statusBarHeight + 'px' }">
			<view class="navbar-row">
				<view class="nav-left" @click="goBack">
					<u-icon name="arrow-left" color="#1a1a1a" size="36"></u-icon>
				</view>
				<view class="nav-title">选择内容</view>
				<view class="nav-right"></view>
			</view>
		</view>

		<!-- 页签切换 -->
		<view class="product-tabs">
			<text
				v-for="tab in visibleTabs"
				:key="tab.key"
				class="tab-item"
				:class="{ active: currentTab === tab.key }"
				@click="switchTab(tab.key)"
			>{{ tab.name }}</text>
		</view>

		<!-- 搜索栏（时间/PDF 选择不需要搜索） -->
		<view class="product-search" v-if="currentTab !== 'time' && currentTab !== 'pdf'">
			<u-search
				v-model="searchKeyword"
				:placeholder="currentTab === 'product' ? '搜索商品' : currentTab === 'tag' ? '搜索标签' : currentTab === 'friend' ? '搜索好友' : '搜索标签组'"
				:show-action="true"
				action-text="搜索"
				height="72"
				shape="round"
				bg-color="#f5f5f5"
				@search="handleSearch"
				@custom="handleSearch"
			></u-search>
		</view>

		<!-- 时间选项 -->
		<view class="time-options-wrap" v-if="currentTab === 'time'">
			<scroll-view scroll-y class="time-scroll">
				<view class="time-options">
					<view
						v-for="opt in timeOptions"
						:key="opt.key"
						class="time-option"
						:class="{ active: selectedTimeKeys.includes(opt.key) }"
						@click="toggleTimeOption(opt)"
					>
						<text class="time-option-text">{{ opt.name }}</text>
					</view>
				</view>
			</scroll-view>
		</view>

		<!-- 商品列表 -->
		<view class="product-list-wrap" v-if="currentTab === 'product'">
			<local-z-paging
				ref="paging"
				v-model="productList"
				:default-page-size="20"
				:fixed="false"
				@query="queryList"
			>
			<view
				v-for="(item, idx) in productList"
				:key="item.id"
				class="product-row"
				@click="toggleProduct(item)"
			>
				<view class="product-select">
					<!-- 单选模式 radio -->
					<view v-if="mode === 'single'" class="radio-circle" :class="{ active: selectedProductId === item.id }">
						<view v-if="selectedProductId === item.id" class="radio-dot"></view>
					</view>
					<!-- 多选模式 checkbox -->
					<view v-else class="checkbox-square" :class="{ active: selectedProductIds.includes(item.id) }">
						<u-icon v-if="selectedProductIds.includes(item.id)" name="checkmark" color="#fff" size="20"></u-icon>
					</view>
				</view>
				<view class="product-item">
					<ImageCardComponent v-if="item.imageList" :dataList="praseImageListToObjList(item.imageList)"></ImageCardComponent>
					<view v-else class="product-thumb-placeholder"></view>
					<view class="product-detail-info">
						<view class="product-title-main">
							<template v-if="item.name">
								{{ item.name }}
							</template>
							<template v-else-if="item.description">
								{{ item.description }}
							</template>
						</view>
						<view class="product-info-price">
							<view class="product-info">
								<view class="product-title">{{ formatTime(item.updateTime) }}</view>
							</view>
							<view class="product-price-col" v-if="formatPrice(item.price)">
								<view class="product-price">¥<text>{{ formatPrice(item.price) }}</text></view>
							</view>
						</view>
					</view>
				</view>
			</view>
			<view v-if="productList.length" style="height: 20rpx"></view>
		</local-z-paging>
		</view>

		<!-- 标签列表 -->
		<view class="tag-list-wrap" v-if="currentTab === 'tag'">
			<scroll-view scroll-y class="tag-scroll">
				<view v-if="tagLoading" class="loading-container">
					<u-loading mode="circle" size="48"></u-loading>
					<view class="loading-text">加载中...</view>
				</view>
				<view v-else-if="filteredTagList.length === 0" class="empty-container">
					<u-icon name="file-text" size="72" color="#d6d6d6"></u-icon>
					<view class="empty-text">暂无数据</view>
				</view>
				<view v-else>
					<view
						v-for="(item, index) in filteredTagList"
						:key="item.id"
						class="tag-row"
						@click="toggleTag(item)"
					>
						<view class="tag-select">
							<view v-if="tagMode === 'single'" class="radio-circle" :class="{ active: selectedTagId === item.id }">
								<view v-if="selectedTagId === item.id" class="radio-dot"></view>
							</view>
							<view v-else class="checkbox-square" :class="{ active: selectedTagIds.includes(item.id) }">
								<u-icon v-if="selectedTagIds.includes(item.id)" name="checkmark" color="#fff" size="20"></u-icon>
							</view>
						</view>
						<image v-if="item.categoryIcon" :src="getTagIconUrl(item)" class="tag-icon"></image>
						<view class="tag-name">{{ item.categoryName }}</view>
					</view>
				</view>
			</scroll-view>
		</view>

		<!-- 标签组列表 -->
		<view class="tag-group-list-wrap" v-if="currentTab === 'tagGroup'">
			<scroll-view scroll-y class="tag-group-scroll">
				<view v-if="tagGroupLoading" class="loading-container">
					<u-loading mode="circle" size="48"></u-loading>
					<view class="loading-text">加载中...</view>
				</view>
				<view v-else-if="filteredTagGroupList.length === 0" class="empty-container">
					<u-icon name="file-text" size="72" color="#d6d6d6"></u-icon>
					<view class="empty-text">暂无数据</view>
				</view>
				<view v-else>
					<view
						v-for="(item, index) in filteredTagGroupList"
						:key="item.id"
						class="tag-group-row"
						@click="toggleTagGroup(item)"
					>
						<view class="tag-group-select">
							<view v-if="tagGroupMode === 'single'" class="radio-circle" :class="{ active: selectedTagGroupId === item.id }">
								<view v-if="selectedTagGroupId === item.id" class="radio-dot"></view>
							</view>
							<view v-else class="checkbox-square" :class="{ active: selectedTagGroupIds.includes(item.id) }">
								<u-icon v-if="selectedTagGroupIds.includes(item.id)" name="checkmark" color="#fff" size="20"></u-icon>
							</view>
						</view>
						<view class="tag-group-content">
							<view class="tag-group-title">
								<text class="tag-group-name">{{ item.categoryName }}</text>
								<text class="tag-group-count">({{ item.childrenCount }})</text>
							</view>
							<view v-if="item.children && item.children.length > 0" class="children-preview">
								{{ formatChildrenNames(item.children) }}
							</view>
						</view>
					</view>
				</view>
			</scroll-view>
		</view>

		<!-- 好友列表（mode !== 'single' 支持多选） -->
		<view class="friend-list-wrap" v-if="currentTab === 'friend'">
			<scroll-view scroll-y class="friend-scroll">
				<view class="friend-tip">
					<text class="friend-tip-text">选择后可跳转至Ta的相册</text>
				</view>
				<view v-if="friendLoading" class="loading-container">
					<u-loading mode="circle" size="48"></u-loading>
					<view class="loading-text">加载中...</view>
				</view>
				<view v-else-if="filteredFriendList.length === 0" class="empty-container">
					<u-icon name="file-text" size="72" color="#d6d6d6"></u-icon>
					<view class="empty-text">暂无好友</view>
				</view>
				<view v-else>
					<view
						v-for="(item, index) in filteredFriendList"
						:key="item.id"
						class="tag-row"
						@click="toggleFriend(item)"
					>
						<view class="tag-select">
							<!-- 单选模式 radio -->
							<view v-if="mode === 'single'" class="radio-circle" :class="{ active: selectedFriendIds[0] === item.id }">
								<view v-if="selectedFriendIds[0] === item.id" class="radio-dot"></view>
							</view>
							<!-- 多选模式 checkbox -->
							<view v-else class="checkbox-square" :class="{ active: selectedFriendIds.includes(item.id) }">
								<u-icon v-if="selectedFriendIds.includes(item.id)" name="checkmark" color="#fff" size="20"></u-icon>
							</view>
						</view>
						<image :src="getFriendAvatarUrl(item)" class="tag-icon"></image>
						<view class="friend-info">
							<view class="friend-name-row">
								<text class="tag-name">{{ item.nickname }}</text>
								<text v-if="item.isVip" class="friend-vip">VIP</text>
							</view>
							<text v-if="item.memo" class="friend-memo">{{ item.memo }}</text>
						</view>
					</view>
				</view>
			</scroll-view>
		</view>

		<!-- PDF 列表（mode !== 'single' 支持多选，下拉刷新/分页加载） -->
		<view class="pdf-list-wrap" v-if="currentTab === 'pdf'">
			<local-z-paging
				ref="pdfPaging"
				v-model="pdfList"
				:default-page-size="10"
				:fixed="false"
				empty-view-text="暂无PDF文件"
				@query="queryPdfList"
			>
				<!-- 上传按钮 -->
				<view class="pdf-upload-btn" @click="choosePdf">
					<text class="pdf-upload-plus">+</text>
					<text class="pdf-upload-text">{{ pdfUploading ? '上传中...' : '上传PDF' }}</text>
				</view>

				<view
					v-for="item in pdfList"
					:key="item.id"
					class="pdf-row"
					@click="togglePdf(item)"
				>
					<view class="tag-select">
						<!-- 单选模式 radio -->
						<view v-if="mode === 'single'" class="radio-circle" :class="{ active: selectedPdfIds[0] === item.id }">
							<view v-if="selectedPdfIds[0] === item.id" class="radio-dot"></view>
						</view>
						<!-- 多选模式 checkbox -->
						<view v-else class="checkbox-square" :class="{ active: selectedPdfIds.includes(item.id) }">
							<u-icon v-if="selectedPdfIds.includes(item.id)" name="checkmark" color="#fff" size="20"></u-icon>
						</view>
					</view>
					<view class="pdf-icon">
						<u-icon name="file-text" color="#ffffff" size="34"></u-icon>
						<text class="pdf-icon-text">PDF</text>
					</view>
					<view class="pdf-info">
						<text class="pdf-name">{{ item.name }}</text>
						<text class="pdf-size">{{ formatFileSize(item.size) }}</text>
					</view>
					<view class="pdf-delete" @click.stop="removePdf(item)">
						<u-icon name="trash" color="#666" size="36"></u-icon>
						<text class="pdf-delete-text">删除</text>
					</view>
				</view>
				<view v-if="pdfList.length" style="height: 20rpx"></view>
			</local-z-paging>
		</view>

		<!-- 底部确认按钮 -->
		<view class="footer">
			<view class="confirm-btn" @click="confirmSelection">确定</view>
			<view class="safe-area"></view>
		</view>
	</view>
</template>

<script>
import { uploadUrl } from '@/utils/BaseUrl';
import { getListThumbUrl, normalizeImageUrl } from '@/utils/imageUrl.js';
import { formatRelativeDayPrecise, parseSpec } from '@/utils/validate.js';
import { TIME_OPTIONS } from './decorateShopConfig.js';
import { launchAppMiniProgramPage } from '@/utils/paymentBridge.js';
import pdfCache from '@/utils/pdfCache.js';
import ImageCardComponent from './components/ImageCardComponent.vue';
import LocalZPaging from '@/uni_modules/z-paging/components/z-paging/z-paging.vue';

export default {
	components: {
		ImageCardComponent,
		LocalZPaging,
	},
	data() {
		return {
			statusBarHeight: 0,
			mode: 'single',
			categoryMode: null, // 标签/标签组二合一模式覆盖（null 时服从总 mode）
			currentType: null, // 调用方传入的当前列表类型，提交时若与所选类型不同则弹窗确认
			maxBatchSelect: 20, // 多选（批量）上限数，由调用方通过 URL 参数 maxBatchSelect 控制；非法或 <=0 时保持默认 20
			tabs: [], // 指定显示的页签（空数组表示全部）
			currentTab: '',
			searchKeyword: '',
			selectedProductId: null,
			selectedProductIds: [],
			userId: null,
			productList: [],
			tagList: [],
			selectedTagId: null,
			selectedTagIds: [],
			tagLoading: false,
			tagGroupList: [],
			selectedTagGroupId: null,
			selectedTagGroupIds: [],
			tagGroupLoading: false,
			// 时间选项（单选/多选）
			timeOptions: TIME_OPTIONS,
			selectedTimeKeys: [],
			// 好友列表（单选/多选）
			friendList: [],
			selectedFriendIds: [],
			friendLoading: false,
			// PDF 文件列表（服务端店铺PDF，z-paging 分页，mode !== 'single' 支持多选）
			pdfList: [],
			selectedPdfIds: [],
			pdfUploading: false,
			// 已发起 PDF 上传（跳转小程序上传页 / 拉起微信小程序），返回本页时刷新列表
			pdfUploadPendingRefresh: false,
		};
	},

	computed: {
		// 页签定义（tabs 参数过滤后展示，未指定时全部显示）
		visibleTabs() {
			const all = [
				{ key: 'product', name: '商品' },
				{ key: 'tag', name: '标签' },
				{ key: 'tagGroup', name: '标签组' },
				{ key: 'time', name: '时间' },
				{ key: 'friend', name: '好友' },
				{ key: 'pdf', name: 'PDF' },
			];
			console.log("this.tabs", this.tabs);
			if (!this.tabs || this.tabs.length === 0) return all;
			return all.filter((t) => this.tabs.includes(t.key));
		},
		// 标签选择模式：categoryMode 优先，未指定时服从总 mode
		tagMode() {
			return this.categoryMode || this.mode;
		},
		tagGroupMode() {
			return this.categoryMode || this.mode;
		},
		filteredTagList() {
			if (!this.searchKeyword) return this.tagList;
			const keyword = this.searchKeyword.trim().toLowerCase();
			return this.tagList.filter(tag => 
				tag.categoryName && tag.categoryName.toLowerCase().includes(keyword)
			);
		},
		filteredTagGroupList() {
			if (!this.searchKeyword) return this.tagGroupList;
			const keyword = this.searchKeyword.trim().toLowerCase();
			return this.tagGroupList.filter(tagGroup =>
				tagGroup.categoryName && tagGroup.categoryName.toLowerCase().includes(keyword)
			);
		},
		// 好友按昵称/备注本地过滤
		filteredFriendList() {
			if (!this.searchKeyword) return this.friendList;
			const keyword = this.searchKeyword.trim().toLowerCase();
			return this.friendList.filter(friend =>
				(friend.nickname && friend.nickname.toLowerCase().includes(keyword)) ||
				(friend.memo && friend.memo.toLowerCase().includes(keyword))
			);
		},
	},
	onShow() {
		// 从小程序上传页返回 / 从微信小程序切回 App：刷新 PDF 列表以显示新上传的文件
		if (this.pdfUploadPendingRefresh && this.currentTab === 'pdf' && this.$refs.pdfPaging) {
			this.pdfUploadPendingRefresh = false;
			this.$refs.pdfPaging.reload();
		}
	},
	onLoad(options) {
		const sys = uni.getSystemInfoSync();
		this.statusBarHeight = sys.statusBarHeight || 0;
		this.mode = options.mode || 'single';
		// 标签/标签组二合一模式参数：未指定时服从总 mode
		this.categoryMode = options.categoryMode || null;
		this.currentType = options.currentType || null;
		// 多选上限：调用方传入正整数时生效，否则保持默认 20
		const parsedMaxBatch = parseInt(options.maxBatchSelect, 10);
		if (!isNaN(parsedMaxBatch) && parsedMaxBatch > 0) {
			this.maxBatchSelect = parsedMaxBatch;
		}
		// 指定显示页签：逗号分隔，如 tabs=product,tag,time
		this.tabs = options.tabs ? options.tabs.split(',').map((s) => s.trim()).filter(Boolean) : [];
		this.userId = uni.getStorageSync('id');
		const requestedTab = options.type || 'product';
		// 初始页签不在可见范围内时回退到第一个可见页签
		this.currentTab = this.visibleTabs.some((t) => t.key === requestedTab)
			? requestedTab
			: (this.visibleTabs[0] ? this.visibleTabs[0].key : requestedTab);

		if (this.currentTab === 'tag' && this.tagList.length === 0 && !this.tagLoading) {
			this.loadTags();
		} else if (this.currentTab === 'tagGroup' && this.tagGroupList.length === 0 && !this.tagGroupLoading) {
			this.loadTagGroups();
		} else if (this.currentTab === 'friend' && this.friendList.length === 0 && !this.friendLoading) {
			this.loadFriends();
		}

		if (this.mode === 'single') {
			if (this.currentTab === 'product') {
				this.selectedProductId = options.selectedProductId ? options.selectedProductId : null;
			} else if (this.currentTab === 'time') {
				this.selectedTimeKeys = options.selectedTimeKey ? [options.selectedTimeKey] : [];
			} else if (this.currentTab === 'friend') {
				this.selectedFriendIds = options.selectedFriendId ? [options.selectedFriendId] : [];
			} else if (this.currentTab === 'pdf') {
				this.selectedPdfIds = options.selectedPdfId ? [options.selectedPdfId] : [];
			}
		} else {
			if (this.currentTab === 'product') {
				this.selectedProductIds = options.selectedProductIds ? JSON.parse(options.selectedProductIds) : [];
			} else if (this.currentTab === 'pdf') {
				this.selectedPdfIds = options.selectedPdfIds ? JSON.parse(options.selectedPdfIds) : [];
			}
		}
		// 标签/标签组：选择模式独立于总 mode（categoryMode 优先）
		if (this.currentTab === 'tag') {
			if (this.tagMode === 'single') {
				this.selectedTagId = options.selectedTagId ? options.selectedTagId : null;
			} else {
				this.selectedTagIds = options.selectedTagIds ? JSON.parse(options.selectedTagIds) : [];
			}
		} else if (this.currentTab === 'tagGroup') {
			if (this.tagGroupMode === 'single') {
				this.selectedTagGroupId = options.selectedTagGroupId ? options.selectedTagGroupId : null;
			} else {
				this.selectedTagGroupIds = options.selectedTagGroupIds ? JSON.parse(options.selectedTagGroupIds) : [];
			}
		}
	},
	methods: {
		goBack() {
			uni.navigateBack();
		},
		/** 搜索触发 */
		handleSearch() {
			if (this.currentTab === 'product' && this.$refs.paging) {
				this.$refs.paging.reload();
			}
		},
		/** 构建查询参数 */
		createQueryParams() {
			return {
				sortType: 'comprehensive',
				status: 'published',
				keyword: this.searchKeyword.trim(),
			};
		},
		/** z-paging 列表查询回调 */
		async queryList(pageNo, pageSize) {
			try {
				const params = this.createQueryParams();
				params.page = pageNo;
				params.size = pageSize;

				if (pageNo === 1) {
					uni.showLoading({ title: '加载中...', mask: false });
				}

				const res = await this.$get(`/product/userLite/${this.userId}`, params, { showLoading: false });
				let list = (res && res.data && res.data.products) ? res.data.products : [];

				// 首屏检查预选商品是否在列表中，不存在则单独获取并置顶
				if (pageNo === 1 && this.selectedProductId) {
					const exists = list.some((p) => String(p.id) === String(this.selectedProductId));
					if (!exists) {
						try {
							const detail = await this.$get(`/product/${this.selectedProductId}`);
							if (detail && detail.data) {
								const product = detail.data.product || detail.data;
								if (product && product.id) {
									list = [product, ...list];
								}
							}
						} catch (e) {
							console.warn('[selectProduct] 获取预选商品详情失败:', e);
						}
					}
				}

				await this.$refs.paging.complete(list);
			} catch (error) {
				console.error('[selectProduct][queryList] 查询失败:', error);
				this.$refs.paging.complete(false);
			} finally {
				uni.hideLoading();
			}
		},
		/** 格式化价格 */
		formatPrice(price) {
			if (price === null || price === undefined || price === '') return null;
			const num = typeof price === 'number' ? price : parseFloat(price);
			if (isNaN(num) || num === 0) return null;
			return num.toFixed(2);
		},
		/** 获取缩略图 URL */
		getThumbUrl(item) {
			if (!item) return '';
			let img = item.image || (item.imageList && item.imageList[0]) || '';
			if (typeof img === 'object') {
				img = (img && (img.filePath || img.url)) || '';
			}
			return img ? getListThumbUrl(img, uploadUrl) : '';
		},
		/** 批量（多选）选择上限校验：达到上限时提示并阻止继续添加（上限数由 maxBatchSelect 参数控制） */
		_checkBatchLimit(currentLen) {
			const MAX_BATCH_SELECT = this.maxBatchSelect;
			if (currentLen >= MAX_BATCH_SELECT) {
				uni.showToast({ title: `最多选择 ${MAX_BATCH_SELECT} 条`, icon: 'none' });
				return false;
			}
			return true;
		},
		toggleProduct(item) {
			if (this.mode === 'single') {
				this.selectedProductId = this.selectedProductId === item.id ? null : item.id;
			} else {
				const idx = this.selectedProductIds.indexOf(item.id);
				if (idx >= 0) {
					this.selectedProductIds.splice(idx, 1);
				} else {
					if (!this._checkBatchLimit(this.selectedProductIds.length)) return;
					this.selectedProductIds.push(item.id);
				}
			}
		},
		switchTab(tab) {
			if (this.currentTab === tab) {
				return;
			}
			this.currentTab = tab
			if (tab === 'tag' && this.tagList.length === 0 && !this.tagLoading) {
				this.loadTags();
			}
			if (tab === 'tagGroup' && this.tagGroupList.length === 0 && !this.tagGroupLoading) {
				this.loadTagGroups();
			}
			if (tab === 'friend' && this.friendList.length === 0 && !this.friendLoading) {
				this.loadFriends();
			}
		},
		async loadTags() {
			this.tagLoading = true;
			try {
				const res = await this.$get('/product/category/level/2', {}, { showLoading: false });
				if (res.success) {
					this.tagList = res.data;
				}
			} catch (e) {
				console.error('[selectProduct] 加载标签失败:', e);
			} finally {
				this.tagLoading = false;
			}
		},
		async loadTagGroups() {
			this.tagGroupLoading = true;
			try {
				const res = await this.$get('/product/category/level/1', {}, { showLoading: false });
				if (res.success) {
					this.tagGroupList = res.data;
				}
			} catch (e) {
				console.error('[selectProduct] 加载标签组失败:', e);
			} finally {
				this.tagGroupLoading = false;
			}
		},
		toggleTag(item) {
			if (this.tagMode === 'single') {
				this.selectedTagId = this.selectedTagId === item.id ? null : item.id;
			} else {
				const idx = this.selectedTagIds.indexOf(item.id);
				if (idx >= 0) {
					this.selectedTagIds.splice(idx, 1);
				} else {
					if (!this._checkBatchLimit(this.selectedTagIds.length)) return;
					this.selectedTagIds.push(item.id);
				}
			}
		},
		toggleTagGroup(item) {
			if (this.tagGroupMode === 'single') {
				this.selectedTagGroupId = this.selectedTagGroupId === item.id ? null : item.id;
			} else {
				const idx = this.selectedTagGroupIds.indexOf(item.id);
				if (idx >= 0) {
					this.selectedTagGroupIds.splice(idx, 1);
				} else {
					if (!this._checkBatchLimit(this.selectedTagGroupIds.length)) return;
					this.selectedTagGroupIds.push(item.id);
				}
			}
		},
		getTagIconUrl(item) {
			if (!item.categoryIcon) return '';
			if (item.categoryIcon.indexOf('http') > -1) {
				return item.categoryIcon;
			} else {
				return uploadUrl + item.categoryIcon.replace(/\/uploads\//g, '');
			}
		},
		formatChildrenNames(children = []) {
			return children
				.map((item) => String((item && item.categoryName) || '').trim())
				.filter(Boolean)
				.join(',');
		},
		formatTime(updateTime) {
			return formatRelativeDayPrecise(updateTime);
		},
		parseSpecList(specList) {
			return parseSpec(specList);
		},
		isVideoUrl(url) {
			if (!url) return false;
			const u = url.toLowerCase();
			return u.endsWith('.mp4') || u.endsWith('.mov') || u.endsWith('.avi') || u.includes('/video/');
		},
		getListThumbUrlFull(img) {
			const url = this.getThumbUrl({ image: img });
			if (!url) return '';
			if (url.includes('.myqcloud.com/') || url.includes('.cos.')) {
				return url.split('?')[0] + '?imageMogr2/thumbnail/400x/format/webp/quality/80';
			}
			return url;
		},
		praseImageListToObjList(listStr) {
			const list = this.parseSpecList(listStr);
			const result = [];
			for (let i = 0; i < list.length; i++) {
				let tempUrl = list[i];
				tempUrl = this.getListThumbUrlFull(tempUrl);
				const isVideo = this.isVideoUrl(tempUrl);
				if (isVideo) {
					let coverUrl = '';
					if (tempUrl.includes('/api/files/')) {
						coverUrl = tempUrl.replace(/\.mp4$/i, '.jpeg');
					} else {
						i++;
						coverUrl = list[i];
						coverUrl = this.getListThumbUrlFull(coverUrl);
					}
					result.push({ fileUrl: tempUrl, coverUrl, fileType: 'video' });
				} else {
					result.push({ fileUrl: tempUrl, coverUrl: '', fileType: 'image' });
				}
			}
			return result;
		},
		/** 时间选项选择（mode !== 'single' 支持多选；单选可再点取消） */
		toggleTimeOption(opt) {
			if (this.mode !== 'single') {
				const idx = this.selectedTimeKeys.indexOf(opt.key);
				if (idx >= 0) {
					this.selectedTimeKeys.splice(idx, 1);
				} else {
					if (!this._checkBatchLimit(this.selectedTimeKeys.length)) return;
					this.selectedTimeKeys.push(opt.key);
				}
			} else {
				this.selectedTimeKeys = this.selectedTimeKeys[0] === opt.key ? [] : [opt.key];
			}
		},
		/** 加载好友（关注）列表 */
		async loadFriends() {
			this.friendLoading = true;
			try {
				const res = await this.$get('/user/follow/following', {
					searchWords: this.searchKeyword.trim()
				}, { showLoading: false });
				if (res && res.code === 200) {
					this.friendList = res.data.list || [];
				}
			} catch (e) {
				console.error('[selectProduct] 加载好友列表失败:', e);
			} finally {
				this.friendLoading = false;
			}
		},
		/** 好友选择（mode !== 'single' 支持多选；单选可再点取消） */
		toggleFriend(item) {
			if (this.mode !== 'single') {
				const idx = this.selectedFriendIds.indexOf(item.id);
				if (idx >= 0) {
					this.selectedFriendIds.splice(idx, 1);
				} else {
					if (!this._checkBatchLimit(this.selectedFriendIds.length)) return;
					this.selectedFriendIds.push(item.id);
				}
			} else {
				this.selectedFriendIds = this.selectedFriendIds[0] === item.id ? [] : [item.id];
			}
		},
		/** 好友头像 URL */
		getFriendAvatarUrl(item) {
			if (!item.avatarName) return '/static/tabbar/user.png';
			return uploadUrl + item.avatarName.replace(/\/uploads\//g, '');
		},
		/** z-paging PDF 列表查询回调（GET /shop/pdf/list，分页） */
		async queryPdfList(pageNo, pageSize) {
			try {
				const res = await this.$get('/shop/pdf/list', {
					shopId: this.userId,
					page: pageNo,
					size: pageSize
				}, { showLoading: false });
				const data = (res && res.data) || {};
				const list = (data.list || []).map((item) => ({
					...item,
					name: item.fileName || '未命名.pdf'
				}));
				if (this.$refs.pdfPaging) {
					await this.$refs.pdfPaging.complete(list);
				}
			} catch (e) {
				console.error('[selectProduct] 加载PDF列表失败:', e);
				if (this.$refs.pdfPaging) {
					this.$refs.pdfPaging.complete(false);
				}
			}
		},
		/** 点击上传按钮：微信小程序跳独立上传页；App 拉起微信小程序；H5 仅提示 */
		choosePdf() {
			if (this.pdfUploading) return;
			// #ifdef MP-WEIXIN
			this.pdfUploadPendingRefresh = true;
			uni.navigateTo({
				url: `/subpages/shop/decorateShop/pdfUpload`
			});
			// #endif
			// #ifdef APP-PLUS
			this.launchWechatMiniProgramUpload();
			// #endif
			// #ifdef H5
			uni.showToast({ title: '请使用微信小程序完成PDF上传', icon: 'none', duration: 2500 });
			// #endif
		},
		/** APP 端：拉起微信小程序的 PDF 上传页（携带 userId 防止登录用户不同），切回后 onShow 刷新列表 */
		async launchWechatMiniProgramUpload() {
			try {
				this.pdfUploadPendingRefresh = true;
				// uni.showLoading({ title: '正在拉起微信...', mask: true });
				await launchAppMiniProgramPage(`subpages/shop/decorateShop/pdfUpload?userId=${this.userId}`);
			} catch (e) {
				this.pdfUploadPendingRefresh = false;
				uni.showToast({ title: (e && e.message) || '拉起微信小程序失败', icon: 'none', duration: 2500 });
			} finally {
				// uni.hideLoading();
			}
		},
		/** PDF 选择（mode !== 'single' 支持多选；单选可再点取消） */
		togglePdf(item) {
			if (this.mode !== 'single') {
				const idx = this.selectedPdfIds.indexOf(item.id);
				if (idx >= 0) {
					this.selectedPdfIds.splice(idx, 1);
				} else {
					if (!this._checkBatchLimit(this.selectedPdfIds.length)) return;
					this.selectedPdfIds.push(item.id);
				}
			} else {
				this.selectedPdfIds = this.selectedPdfIds[0] === item.id ? [] : [item.id];
			}
		},
		/** 删除 PDF（DELETE /shop/pdf/{id}，逻辑删除） */
		removePdf(item) {
			uni.showModal({
				title: '删除PDF',
				content: `确定删除「${item.name}」吗？`,
				success: async (res) => {
					if (!res.confirm) return;
					try {
						uni.showLoading({ title: '删除中...' });
						const apiRes = await this.$delete(`/shop/pdf/${item.id}`);
						if (apiRes && apiRes.code === 200) {
							// 同步清理该 PDF 的本地缓存
							pdfCache.remove(item.docId);
							const idx = this.selectedPdfIds.indexOf(item.id);
							if (idx >= 0) {
								this.selectedPdfIds.splice(idx, 1);
							}
							if (this.$refs.pdfPaging) {
								this.$refs.pdfPaging.reload();
							}
							uni.showToast({ title: '删除成功', icon: 'success' });
						} else {
							uni.showToast({ title: (apiRes && apiRes.message) || '删除失败', icon: 'none' });
						}
					} catch (e) {
						console.error('[selectProduct] 删除PDF失败:', e);
					} finally {
						uni.hideLoading();
					}
				}
			});
		},
		/** 文件大小格式化 */
		formatFileSize(bytes) {
			if (!bytes && bytes !== 0) return '';
			if (bytes < 1024) return `${bytes}B`;
			if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(2).replace(/\.?0+$/, '')}K`;
			return `${(bytes / 1024 / 1024).toFixed(2).replace(/\.?0+$/, '')}M`;
		},
		confirmSelection() {
			let ids = [];
			let records = [];
			if (this.currentTab === 'product') {
				if (this.mode === 'single') {
					ids = this.selectedProductId ? [this.selectedProductId] : [];
				} else {
					ids = this.selectedProductIds;
				}
				records = this.pickRecords(this.productList, ids);
			} else if (this.currentTab === 'tag') {
				if (this.tagMode === 'single') {
					ids = this.selectedTagId ? [this.selectedTagId] : [];
				} else {
					ids = this.selectedTagIds;
				}
				records = this.pickRecords(this.tagList, ids);
			} else if (this.currentTab === 'tagGroup') {
				if (this.tagGroupMode === 'single') {
					ids = this.selectedTagGroupId ? [this.selectedTagGroupId] : [];
				} else {
					ids = this.selectedTagGroupIds;
				}
				records = this.pickRecords(this.tagGroupList, ids);
			} else if (this.currentTab === 'time') {
				// 时间类型：只返回所选时间 key，名称由显示方按 TIME_OPTIONS 关联
				if (this.selectedTimeKeys.length > 0) {
					ids = [...this.selectedTimeKeys];
					records = ids.map((key) => ({ id: key }));
				}
			} else if (this.currentTab === 'friend') {
				// 好友类型：单选/多选
				ids = [...this.selectedFriendIds];
				records = this.pickRecords(this.friendList, ids);
			} else if (this.currentTab === 'pdf') {
				// PDF 类型：单选/多选，records 携带文件信息
				ids = [...this.selectedPdfIds];
				records = this.pickRecords(this.pdfList, ids);
			}

			// 与调用方传入的当前类型不同时，先弹窗确认再提交（由调用方清空原列表）
			const typeChanged = !!(this.currentType && this.currentTab !== this.currentType);
			if (ids.length > 0 && typeChanged) {
				const typeNames = { product: '商品', tag: '标签', tagGroup: '标签组', time: '时间', friend: '好友', pdf: 'PDF' };
				uni.showModal({
					title: '提示',
					content: `切换为${typeNames[this.currentTab] || this.currentTab}后，原有的${typeNames[this.currentType] || this.currentType}将被清空，是否继续？`,
					confirmText: '继续',
					cancelText: '取消',
					success: (res) => {
						if (res.confirm) {
							this.emitSelection(ids, records, true);
						}
					},
				});
				return;
			} else {
				this.emitSelection(ids, records, false);
			}
		},
		/** 提交选择结果并返回上一页 */
		emitSelection(ids, records, typeChanged) {
			uni.$emit('productSelected', {
				type: this.currentTab,
				ids: ids,
				records: records,
				typeChanged: typeChanged
			});
			uni.navigateBack();
		},
		/** 根据 id 列表从列表数据中取出对应的数据对象（保持 ids 顺序） */
		pickRecords(list, ids) {
			if (!ids || ids.length === 0 || !Array.isArray(list)) return [];
			return ids
				.map((id) => list.find((item) => String(item.id) === String(id)))
				.filter(Boolean);
		},
	},
};
</script>

<style scoped lang="scss">
.page { height: 100vh; display: flex; flex-direction: column; background: #f8f8f8; }
.custom-navbar { background: #fff; border-bottom: 1rpx solid #eee; }
.navbar-row { height: 88rpx; display: flex; align-items: center; justify-content: space-between; padding: 0 24rpx; }
.nav-left, .nav-right { width: 80rpx; }
.nav-title { flex: 1; text-align: center; font-size: 34rpx; font-weight: 600; color: #1a1a1a; }

.product-tabs { display: flex; padding: 16rpx 20rpx 8rpx; background: #fff; }
.tab-item { font-size: 28rpx; color: #666; padding: 14rpx 28rpx; border-radius: 20rpx; background: #f5f5f5; }
.tab-item.active { color: #42c36b; background: #eaf8ef; font-weight: 600; }

.product-search { padding: 12rpx 20rpx; background: #fff; }

/* 时间选项（参照"跳转到"按时间的选项样式） */
.time-options-wrap { flex: 1; overflow: hidden; background: #fff; padding: 20rpx 30rpx; }
.time-scroll { height: 100%; }
.time-options { display: flex; flex-wrap: wrap; gap: 20rpx; }
.time-option {
	padding: 14rpx 36rpx;
	border-radius: 32rpx;
	background: #f5f5f5;
}
.time-option.active { background: #eaf8ef; }
.time-option-text { font-size: 28rpx; color: #666; }
.time-option.active .time-option-text { color: #42c36b; font-weight: 600; }

/* z-paging 容器 */
.product-list-wrap { flex: 1; overflow: hidden; padding: 0 30rpx; }

/* 列表 */
.product-row {
	display: flex;
	flex-direction: row;
	align-items: center;
	margin-bottom: 20rpx;
	position: relative;
}
.product-select { flex-shrink: 0; margin-right: 20rpx; }

/* 单选 radio */
.radio-circle { width: 40rpx; height: 40rpx; border-radius: 50%; border: 2rpx solid #dcdcdc; display: flex; align-items: center; justify-content: center; }
.radio-circle.active { border-color: #42c36b; }
.radio-dot { width: 22rpx; height: 22rpx; border-radius: 50%; background: #42c36b; }

/* 多选 checkbox */
.checkbox-square { width: 40rpx; height: 40rpx; border-radius: 8rpx; border: 2rpx solid #dcdcdc; display: flex; align-items: center; justify-content: center; }
.checkbox-square.active { background: #42c36b; border-color: #42c36b; }

.product-thumb-placeholder { width: 160rpx; height: 160rpx; background: #f0f0f0; border-radius: 8rpx; flex-shrink: 0; }

.product-item {
	display: flex;
	flex: 1;
	background: #fff;
	padding: 0;
	border: none;
}
.product-detail-info {
	position: relative;
	display: inline-grid;
	width: 100%;
	height: 160rpx;
	flex: 1;
	overflow: hidden;
	margin-left: 20rpx;
}
.product-title-main {
	font-size: 26rpx;
	color: #222;
	font-weight: 500;
	display: -webkit-box;
	-webkit-box-orient: vertical;
	-webkit-line-clamp: 2;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: normal;
	word-break: break-all;
	line-height: 36rpx;
	max-height: 72rpx;
	padding-right: 120rpx;
	box-sizing: border-box;
}
.product-info-price {
	display: flex;
	width: 100%;
	justify-content: space-between;
}
.product-info .product-title {
	font-size: 24rpx;
	color: #999;
}
.product-price-col {
	min-width: 120rpx;
	display: flex;
	align-items: flex-start;
	justify-content: center;
}
.product-price {
	color: #e33b2e;
	font-weight: bold;
	font-size: 24rpx;
}
.product-price text {
	font-size: 30rpx;
}

.footer { background: #fff; padding: 16rpx 24rpx; border-top: 1rpx solid #eee; }
.confirm-btn { height: 86rpx; border-radius: 43rpx; background: linear-gradient(135deg,#44c56d,#31ad55); color: #fff; font-size: 32rpx; font-weight: 600; display: flex; align-items: center; justify-content: center; }
.safe-area { height: env(safe-area-inset-bottom); }

/* 标签列表 */
.tag-list-wrap { flex: 1; overflow: hidden; padding: 0 30rpx; }

/* 好友列表（复用 tag-row 布局） */
.friend-list-wrap { flex: 1; overflow: hidden; padding: 0 30rpx; }
.friend-scroll { height: 100%; }
.friend-tip { padding: 18rpx 24rpx 6rpx; }
.friend-tip-text { font-size: 24rpx; color: #999; }
.friend-info { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 6rpx; }
.friend-name-row { display: flex; align-items: center; gap: 10rpx; }
.friend-vip {
	flex-shrink: 0;
	font-size: 20rpx;
	font-weight: 700;
	color: #6b4a00;
	background: #f5c542;
	border-radius: 6rpx;
	padding: 2rpx 10rpx;
}
.friend-memo {
	font-size: 24rpx;
	color: #999;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}

/* PDF 列表 */
.pdf-list-wrap { flex: 1; overflow: hidden; padding: 0 30rpx; }
.pdf-upload-btn {
	display: flex;
	align-items: center;
	justify-content: center;
	gap: 10rpx;
	height: 96rpx;
	border-radius: 14rpx;
	background: #f5f6f7;
	margin: 20rpx 0;
}
.pdf-upload-plus { font-size: 40rpx; color: #333; line-height: 1; }
.pdf-upload-text { font-size: 30rpx; color: #333; }
.pdf-row {
	display: flex;
	align-items: center;
	gap: 20rpx;
	padding: 24rpx 0;
	border-bottom: 1rpx solid #f0f0f0;
}
.pdf-icon {
	flex-shrink: 0;
	width: 88rpx;
	height: 88rpx;
	border-radius: 12rpx;
	background: #e94b4b;
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
}
.pdf-icon-text { font-size: 18rpx; color: #ffffff; font-weight: 700; margin-top: 2rpx; }
.pdf-info { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 8rpx; }
.pdf-name {
	font-size: 28rpx;
	color: #333;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}
.pdf-size { font-size: 24rpx; color: #999; }
.pdf-delete {
	flex-shrink: 0;
	display: flex;
	flex-direction: column;
	align-items: center;
	gap: 4rpx;
	padding: 0 8rpx;
}
.pdf-delete-text { font-size: 22rpx; color: #666; }
.tag-scroll { height: 100%; }
.tag-row {
	display: flex;
	align-items: center;
	gap: 20rpx;
	padding: 24rpx 0;
	border-bottom: 1rpx solid #f0f0f0;
}
.tag-select { flex-shrink: 0; }
.tag-icon { width: 80rpx; height: 80rpx; border-radius: 8rpx; flex-shrink: 0; }
.tag-name {
	flex: 1;
	font-size: 30rpx;
	color: #333;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}

/* 标签组列表 */
.tag-group-list-wrap { flex: 1; overflow: hidden; padding: 0 30rpx; }
.tag-group-scroll { height: 100%; }
.tag-group-row {
	display: flex;
	align-items: flex-start;
	gap: 20rpx;
	padding: 24rpx 0;
	border-bottom: 1rpx solid #f0f0f0;
}
.tag-group-select { flex-shrink: 0; margin-top: 8rpx; }
.tag-group-content { flex: 1; min-width: 0; }
.tag-group-title {
	display: flex;
	align-items: flex-start;
	gap: 8rpx;
	font-size: 30rpx;
}
.tag-group-name {
	flex: 1;
	overflow: hidden;
	text-overflow: ellipsis;
	display: -webkit-box;
	-webkit-box-orient: vertical;
	-webkit-line-clamp: 2;
	white-space: normal;
	word-break: break-all;
}
.tag-group-count {
	flex-shrink: 0;
	color: #999;
	font-size: 26rpx;
}
.children-preview {
	margin-top: 8rpx;
	font-size: 24rpx;
	color: #999;
	overflow: hidden;
	text-overflow: ellipsis;
	white-space: nowrap;
}

/* 加载和空状态 */
.loading-container {
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	padding-top: 200rpx;
}
.loading-text {
	margin-top: 20rpx;
	font-size: 26rpx;
	color: #999;
}
.empty-container {
	display: flex;
	flex-direction: column;
	align-items: center;
	justify-content: center;
	padding-top: 200rpx;
}
.empty-text {
	margin-top: 20rpx;
	font-size: 26rpx;
	color: #999;
}
</style>