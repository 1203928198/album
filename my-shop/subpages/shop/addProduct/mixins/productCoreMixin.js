/**
 * 页面核心逻辑：数据初始化、选择器、标签、UI 交互、编辑回显
 * 依赖：this.product, this.id, this.transferId, this.uploadUrl
 */
import { safeParseJson, normalizePrice, parseDocIdList } from '../helpers/dataNormalize.js';
import { normalizeDuplicateFilesInMediaList, buildUploaderExistingItem } from '../helpers/mediaHelpers.js';
import { normalizeSpecListForUI } from '../helpers/specHelpers.js';

export default {
	data() {
		return {
			followingList: [],
            generatingSearchCode: false,
			dataList: [],
			customerTagMap: {},
			editReferenceCategoryList: [],
			editReferenceSourceList: []
		};
	},

	computed: {
		categoryText() {
			if (!this.product.categoryList || this.product.categoryList.length === 0) return '';
			return this.product.categoryList.map(item => item.categoryName).join('，');
		},

		viewerText() {
			if (!this.product.viewer) return '';
			const value = String(this.product.viewer);
			// 兼容新建默认 "0" 与编辑回显的数字编码
			if (value === '0' || value === '所有人可见') return '所有人可见';
			if (value === '1' || value === '仅自己可见') return '仅自己可见';
            if (value === '2') return '指定用户可见';
			const item = this.viewers.find(v => v.value === value);
			return item ? item.label : '';
		},

		sourceText() {
			if (!this.product.sourceUserId || this.product.sourceUserId.length === 0) return '';
			return this.product.sourceUserId.map(item => item.nickname).join('，');
		},

		searchCode() {
			return this.product.searchCode || '';
		}
	},

	methods: {
		normalizeProductViewer(value) {
			const normalized = String(value == null ? '' : value).trim().toLowerCase();
            if (['2','selected','指定用户','指定用户可见'].includes(normalized)) return '2';
			return ['1', 'private', 'private_only', 'only_self', 'self', '仅自己可见', '私密'].includes(normalized) ?
				'1' : '0';
		},
		toggleExpand() {
			this.isExpand = !this.isExpand;
			uni.setStorageSync('addProduct_isExpand', this.isExpand);
			if (this.isExpand) {
				this.$nextTick(() => {
					this.scrollIntoViewId = '';
					setTimeout(() => {
						this.scrollIntoViewId = 'more-settings';
						setTimeout(() => {
							this.scrollIntoViewId = '';
						}, 300);
					}, 50);
				});
			}
		},

		insertDetailTag() {
			const prefix = this.product.description ? '\n' : '';
			this.product.description += prefix + '#详情\n';
		},

		insertMatchTag() {
			const prefix = this.product.description ? '\n' : '';
			this.product.description += prefix + '#搭配\n';
			this.product.hasMatch = true;
		},

        async generateSearchCode() {
            if (this.generatingSearchCode) return;
            this.generatingSearchCode = true;
            try {
                const result = await this.$post('/user/search/code', {}, {showLoading:false,showError:false});
                if (!result || result.code !== 200 || !/^S[A-F0-9]{11}$/.test(result.data || '')) throw new Error(result && result.message || '搜索码生成失败');
                this.product.searchCode = result.data;
                uni.showToast({title:'搜索码已生成，保存商品后生效',icon:'none'});
            } catch (error) { uni.showToast({title:error.message || '生成失败，请重试',icon:'none'}); }
            finally { this.generatingSearchCode = false; }
        },

		async loadCustomerTagMap() {
			try {
				const res = await this.$get('/customer/tag/list', {}, {
					showLoading: false,
				});
				if (res && (res.code === 200 || res.success)) {
					const map = {};
					(res.data || []).forEach(item => {
						if (!item || item.id === null || item.id === undefined) return;
						map[String(item.id)] = item.name || String(item.id);
					});
					this.customerTagMap = map;
				}
			} catch (e) { }
		},

		formatTagNames(ids) {
			if (!Array.isArray(ids) || ids.length === 0) return '';
			return ids.map(id => this.customerTagMap[String(id)] || id).join(",");
		},

		handleAudienceSettingChange(data) {
			if (data.field && this.product[data.field]) {
				this.product[data.field].type = data.type;
				this.product[data.field].users = data.users;
				this.$forceUpdate();
			}
		},

		async infoData() {
			try {
				const data = await this.$get(`/product/category/level/2`, {}, {
					showLoading: false,
				});
				if (data.success || data.code === 200) {
					this.dataList = data.data || [];
				} else {
					this.dataList = [];
				}
			} catch (error) {
				this.dataList = [];
			}
		},

		/**
		 * 加载「来源」候选。
		 *
		 * 2026-10 甲方修正：来源不再取「关注列表」，改为取「供货商列表」
		 * （GET /customer/tag/suppliers，与供货商页面、筛选弹窗同一数据源），
		 * 这样编辑页写入的 sourceUserId 与筛选时选择的来源是同一批人。
		 *
		 * 字段名仍保留 followingList：模板与提交逻辑（sourceText / 回显映射）都在用它，
		 * 这里只换数据源并规范化字段，避免牵连其它代码。
		 */
		async loadFollowData() {
			try {
				const res = await this.$get('/customer/tag/suppliers', {
					page: 1,
					// 编辑页的来源是多选回显场景，一次取够（分页加载在筛选弹窗里做）
					size: 200,
					searchWords: ''
				}, {
					showLoading: false,
					showError: false
				});
				const data = (res && res.data) || {};
				const list = Array.isArray(data.list) ? data.list : [];
				this.followingList = list.map(item => this.normalizeSupplierSource(item));
			} catch (error) {
				console.error('[商品编辑] 加载供货商列表失败:', error);
				this.followingList = [];
			}
		},

		/**
		 * 供货商条目规范化：接口返回 nickname/nickName、avatarName、memo，
		 * 这里统一成编辑页与来源弹窗都认的 { id, userId, nickname, memo, avatarUrl }。
		 */
		normalizeSupplierSource(item) {
			const raw = item || {};
			const id = raw.id != null ? raw.id : (raw.userId != null ? raw.userId : raw.user_id);
			return {
				id,
				userId: id,
				nickname: raw.nickname || raw.nickName || raw.name || raw.username || '未命名',
				memo: raw.memo || raw.signature || '',
				avatarName: raw.avatarName || '',
				avatarUrl: raw.avatarUrl || raw.userAvatar || raw.avatar || ''
			};
		},

		async loadDeliveryTemplates() {
			try {
				const result = await this.$get('/user/delivery-templates', {}, {
					showLoading: false,
					showError: false
				});
				if (result && (result.code === 200 || result.success)) {
					// 接口只返回当前登录用户的模板；后端保存时也会二次校验归属。
					this.deliveryTemplates = Array.isArray(result.data) ? result.data : [];
				} else {
					this.deliveryTemplates = [];
				}
			} catch (error) {
				this.deliveryTemplates = [];
			}
		},

		// 打开运费模板选择弹层：立即展示模板基础信息，区域明细后台拉取（首次打开不用等接口）
		openDeliveryTemplatePicker() {
			this.showDeliveryTemplatePicker = true;
			this.loadDeliveryTemplateAreas();
		},

		// 拉取每个模板的区域明细（含运费区域）供弹层展示；缓存避免重复请求。
		async loadDeliveryTemplateAreas() {
			const templates = Array.isArray(this.deliveryTemplates) ? this.deliveryTemplates : [];
			if (templates.length === 0) return;
			if (this._deliveryTemplateAreasLoading) return;
			this._deliveryTemplateAreasLoading = true;
			try {
				const results = await Promise.all(templates.map(template => {
					if (!template || !template.id) return Promise.resolve(null);
					return this.$get(`/user/delivery-templates/${template.id}/detail`, {}, {
						showLoading: false,
						showError: false
					}).then(res => ({
						id: template.id,
						areas: res && (res.code === 200 || res.success) && res.data ? (res.data.shippingAreas || []) : []
					})).catch(() => ({ id: template.id, areas: [] }));
				}));
				const areaMap = {};
				(results || []).forEach(item => {
					if (item) areaMap[item.id] = item.areas;
				});
				this.deliveryTemplates = templates.map(template => ({
					...template,
					detailAreas: areaMap[template.id] || []
				}));
			} catch (error) {
				console.warn('加载运费模板区域明细失败:', error);
			} finally {
				this._deliveryTemplateAreasLoading = false;
			}
		},

		confirmDeliveryTemplatePicker(selected) {
			const template = Array.isArray(selected) ? selected[0] : selected;
			if (!template || template.value === '' || template.value === null || template.value === undefined) {
				this.product.deliveryTemplateId = null;
				this.showDeliveryTemplatePicker = false;
				return;
			}
			this.product.deliveryTemplateId = Number(template.value);
			this.showDeliveryTemplatePicker = false;
		},

		getTemplateTypeLabel(template) {
			const labels = {
				free: '包邮',
				fixed: '固定运费',
				byWeight: '按重量计费',
				byQuantity: '按件数计费',
				piece: '按件数计费' // 兼容历史数据（旧版创建时写死 piece）
			};
			return labels[template && template.type] || '未设置';
		},

		getTemplateFee(template) {
			if (!template) return '--';
			if (template.type === 'free') return '包邮';
			if (template.type === 'fixed') return `¥${Number(template.fixedPrice || 0).toFixed(2)}`;
			return '阶梯计费';
		},

		getAreaFee(area) {
				if (!area) return '--';
				if (area.type === 'free' || area.conditionFree === true || area.conditionFree === '1' || area.conditionFree === 1 ||
					(area.freeThreshold !== null && area.freeThreshold !== undefined && Number(area.freeThreshold) > 0)) {
					const threshold = area.freeThreshold;
					return threshold ? `满${threshold}免邮` : '包邮';
				}
				if (area.type === 'fixed') return `¥${Number(area.fixedPrice || 0).toFixed(2)}`;
				// 阶梯计费：首件/首重 + 续件/续重
				const baseFee = Number(area.baseFee || 0).toFixed(2);
				if (area.addQuantity || Number(area.addFee || 0) > 0) return `首件 ¥${baseFee}，续件加 ¥${Number(area.addFee || 0).toFixed(2)}`;
				return `首件 ¥${baseFee}`;
			},

			getDeliverySupportText(template) {
				if (!template) return '未设置';
				const parts = [];
				const express = template.expressEnabled === undefined || template.expressEnabled === null || Number(template.expressEnabled) === 1;
				const pickup = Number(template.pickupEnabled) === 1;
				if (express) parts.push('快递');
				if (pickup) parts.push('自提');
				return parts.length ? parts.join('/') : '未设置';
			},

		async waitForReferenceData() {
			if (this._referenceDataPromise) {
				await this._referenceDataPromise;
			}
		},

		syncEditReferenceData() {
			const findById = (list, source) => {
				const sourceId = source && (source.id ?? source.categoryId ?? source.userId);
				if (sourceId === undefined || sourceId === null) return source;
				return (list || []).find(item => {
					const itemId = item && (item.id ?? item.categoryId ?? item.userId);
					return itemId !== undefined && itemId !== null && String(itemId) === String(sourceId);
				}) || source;
			};

			this.product.categoryList = (this.editReferenceCategoryList || [])
				.map(item => findById(this.dataList, item))
				.filter(Boolean);
			this.product.sourceList = (this.editReferenceSourceList || [])
				.map(item => findById(this.followingList, item))
				.filter(Boolean);
		},

		async handleSelectCategory() {
			try {
				await this.waitForReferenceData();
				const resList = await this.$refs.selectCategoryDialog.open(this.product.categoryList);
				this.product.categoryList = resList;
			} catch (error) { }
		},

		async handleSelectSource() {
			try {
				await this.waitForReferenceData();
				const resList = await this.$refs.selectSourceDialog.open(this.product.sourceUserId);
				// sourceUserId 由用户选择的来源生成（数组结构，存储用户的 id 和 nickname）
				this.product.sourceUserId = (resList || [])
					.map(item => ({
						id: item.userId || item.id,
						nickname: item.nickname || item.name || item.username || ''
					}))
					.filter(item => item.id);
			} catch (error) { }
		},

		setViewer(name) {
			const selected = (this.product && this.product[name] && Array.isArray(this.product[name].users)) ?
				this.product[name].users.join(',') :
				'';
			const type = (this.product && this.product[name] && this.product[name].type !== null && this.product[name].type !== undefined) ?
				this.product[name].type :
				'';
			uni.navigateTo({
				url: `/subpages/shop/setViewer/index?field=${name}&type=${encodeURIComponent(type)}&selected=${encodeURIComponent(selected)}`,
				events: {
					getRes: (data) => {
						this.product[name].type = data.type;
						this.product[name].users = data.users;
					},
				},
			});
		},

        async confirmViewerPicker(e) {
            const previous = this.product.viewer;
            this.product.viewer = this.normalizeProductViewer(e && e[0] ? e[0].value : '0');
            if (this.product.viewer === '0') { this.publicScheduleEnabled = false; this.publicScheduleChanged = true; this.publicAt = ''; }
            if (this.product.viewer === '2') {
                const selected = await this.chooseViewerUsers();
                if (!selected && !(this.product.viewerUserIds || []).length) this.product.viewer = previous;
            }
        },
        async chooseViewerUsers() {
            const result = await this.$refs.viewerUsersDialog.open(this.product.viewerUserIds || [], this.product.viewerUsers || []);
            if (result) { this.product.viewerUserIds = result.ids; this.product.viewerUsers = result.users; }
            return !!result;
        },
        changePublicSchedule(enabled) { this.publicScheduleEnabled = enabled; this.publicScheduleChanged = true; if (!enabled) this.publicAt = ''; },
        setPublicDate(date) { this.publicAt = date + ' ' + (this.publicAt.slice(11,16) || '18:00') + ':00'; this.publicScheduleChanged = true; },
        setPublicTime(time) { this.publicAt = (this.publicAt.slice(0,10) || '') + ' ' + time + ':00'; this.publicScheduleChanged = true; },
        async loadExistingSchedules() {
            try {
                const result = await this.$get('/product/schedule/product/' + this.id, {}, {showLoading:false,showError:false});
                if (!result || result.code !== 200 || !Array.isArray(result.data)) return;
                const down = result.data.find(task => Number(task.action) === 2);
                const makePublic = result.data.find(task => Number(task.action) === 3);
                if (down && !this.scheduleChanged) this.scheduleOptions = {scheduleOption:'custom',customTime:String(down.executeTime).replace('T',' ')};
                if (makePublic && !this.publicScheduleChanged) { this.publicScheduleEnabled = true; this.publicAt = String(makePublic.executeTime).replace('T',' '); }
            } catch (error) { console.warn('定时设置加载失败，未操作的任务继续保留'); }
        },

		handleEditDeliveryMethod() {
			this.$refs.editDeliveryMethodDialog.open();
		},

		async queryIdInfo() {
			console.log('[queryIdInfo] 开始加载，id =', this.id);
			const result = await this.$get(
				`/product/detail/${this.id}`, {}, {
				showLoading: false,
			}
			);
			console.log('[queryIdInfo] 接口返回 result =', JSON.stringify(result));
			const data = result.data || {};
			console.log('[queryIdInfo] 原始字段 imageList =', JSON.stringify(data.imageList),
				'| detailList =', JSON.stringify(data.detailList),
				'| imageDocIds =', JSON.stringify(data.imageDocIds),
				'| imageIds =', JSON.stringify(data.imageIds),
				'| detailDocIds =', JSON.stringify(data.detailDocIds),
				'| description =', JSON.stringify(data.description));

            this.loadExistingSchedules();
			const rawSpecList = safeParseJson(data.specList, []);
			const rawSpecDetailList = safeParseJson(data.specDetailList, []);
			const rawCategoryList = safeParseJson(data.categoryList, []);
			const rawSourceList = safeParseJson(data.sourceList, []);
			const parsedImageList = safeParseJson(data.imageList, []);
			const parsedDetailList = safeParseJson(data.detailList, []);
			// 兼容后端将 imageList/detailList 返回为纯 URL 字符串（非 JSON 数组）的情况
			const rawImageList = Array.isArray(parsedImageList)
				? normalizeDuplicateFilesInMediaList(parsedImageList)
				: (typeof parsedImageList === 'string' && parsedImageList.trim() ? [parsedImageList] : []);
			const rawDetailList = Array.isArray(parsedDetailList)
				? normalizeDuplicateFilesInMediaList(parsedDetailList)
				: (typeof parsedDetailList === 'string' && parsedDetailList.trim() ? [parsedDetailList] : []);

			this.product = {
				...this.product,
				...data,
                searchCode: this.id ? (data.searchCode || '') : '',
				// 编辑私密商品时统一映射为选择器可识别的值，用户可直接切回“所有人可见”。
				viewer: this.normalizeProductViewer(data.viewer),
                viewerUserIds: Array.isArray(data.viewerUserIds) ? data.viewerUserIds.map(String) : [],
                viewerUsers: Array.isArray(data.viewerUsers) ? data.viewerUsers : [],
				// 后端以 JSON 字符串存储来源用户，统一解析为数组，避免字符串类型导致回显失败
				sourceUserId: safeParseJson(data.sourceUserId, []),
				description: this.stripImageOnlyDescriptionPlaceholder(data.description),
				specList: normalizeSpecListForUI(Array.isArray(rawSpecList) ? rawSpecList : []),
				price: normalizePrice(data, 'price'),
				price1: normalizePrice(data, 'price1'),
				price2: normalizePrice(data, 'price2'),
				price3: normalizePrice(data, 'price3'),
				price4: normalizePrice(data, 'price4'),
				remark: {
					inventory: (() => {
						const inv = Number(data.inventory);
						const isHuge = Number.isFinite(inv) && inv > 900000;
						const isMulti = Array.isArray(rawSpecDetailList) && rawSpecDetailList.length > 1;
						if (isHuge && !isMulti) return "";
						return data.inventory ?? "";
					})(),
					weight: (() => {
						const w = Number(data.weight);
						if (Number.isFinite(w) && w <= 0) return "";
						return data.weight ?? "";
					})(),
					remark: (data.remark && typeof data.remark === 'object') ? data.remark.remark : (data.remark ?? ""),
					type: (data.remark && typeof data.remark === 'object') ? data.remark.type : (data.remarkType ?? null),
					users: (data.remark && typeof data.remark === 'object')
						? (Array.isArray(data.remark.users) ? data.remark.users : [])
						: safeParseJson(data.remarkUsers, [])
				},
				specDetailList: Array.isArray(rawSpecDetailList)
					? rawSpecDetailList.map((d) => {
						const n = parseInt(d && d.stock, 10);
						if (Number.isFinite(n) && n > 900000) return { ...d, stock: "" };
						const w = parseFloat(d && d.weight);
						if (Number.isFinite(w) && w <= 0) return { ...d, weight: "" };
						return d;
					})
					: [],
			};

			this.product.imageList = Array.isArray(rawImageList) ? rawImageList : [];
			this.product.detailList = Array.isArray(rawDetailList) ? rawDetailList : [];
			// 兼容不同版本后端字段名：imageDocIds / imageIds / imageIdList
			this.product.imageDocIds = parseDocIdList(data.imageDocIds ?? data.imageIds ?? data.imageIdList);
			this.product.detailDocIds = parseDocIdList(data.detailDocIds ?? data.detailIdList);
			this.product.mainImageDocId = data.mainImageDocId ? Number(data.mainImageDocId) : null;

			this.existingImgs1 = this.product.imageDocIds.length
				? Array.from({ length: Math.max(this.product.imageList.length, this.product.imageDocIds.length) }, (_, idx) =>
					buildUploaderExistingItem(this.product.imageList[idx] || '', this.product.imageDocIds[idx] || null, this.uploadUrl))
				: this.product.imageList;

			console.log('[queryIdInfo] product.description =', this.product.description);
			console.log('[queryIdInfo] product.imageList =', this.product.imageList);
			console.log('[queryIdInfo] product.imageDocIds =', this.product.imageDocIds);
			console.log('[queryIdInfo] existingImgs1 =', this.existingImgs1);

			this.existingImgs2 = this.product.detailList.length
				? this.product.detailList.map((url, idx) => buildUploaderExistingItem(url, this.product.detailDocIds[idx] || null, this.uploadUrl))
				: [];

			// 编辑回填「单独上传详情图文案」区：将已保存的详情图/文案作为单独上传内容回显。
			// 商品详情最终展示 = 详情图(detailList/detailDocIds) + description。
			// 回填后：
			//  - separate 区展示已有详情图与文案（不再为空，避免再次编辑时互斥判断失效）
			//  - 后续单独上传图片在既有图上追加，不覆盖老图（handleSeparateDetailSuccess 重建
			//    自 uploader 全量 selectedFiles，含回填的已有图）
			//  - 详情图独立保存；文案与回填快照比较，下方有改动时优先，否则使用上方
			this.product.separateDetailList = [...(this.product.detailList || [])];
			this.product.separateDetailDocIds = [...(this.product.detailDocIds || [])];
			this.product.separateDetailDescription =
				this.product.description == null
					? ""
					: String(this.product.description).trim().length
						? this.product.description
						: "";
			this.initialDescriptions = {
				description: this.product.description == null ? '' : String(this.product.description),
				separateDetailDescription: this.product.separateDetailDescription
			};
			this.existingSeparateDetailImgs = this.product.separateDetailList.length
				? this.product.separateDetailList.map((url, idx) => buildUploaderExistingItem(
						url, this.product.separateDetailDocIds[idx] || null, this.uploadUrl))
				: [];

			this.detailImageSyncStatus = 'idle';

			// 编辑时若已有详情内容，自动展开单独上传详情区并进入可编辑态
			if (
				this.hasSeparateDetailContent &&
				this.hasSeparateDetailContent()
			) {
				this.showDetailEditor = true;
				this.separateDetailEditing = true;
			}

			this.editReferenceCategoryList = Array.isArray(rawCategoryList) ? rawCategoryList : [];
			this.editReferenceSourceList = Array.isArray(rawSourceList) ? rawSourceList : [];
			this.syncEditReferenceData();

			if (Array.isArray(this.product.specDetailList) && this.product.specDetailList.length > 0) {
				this.calculatePriceRanges();
			}
		}
	}
};
