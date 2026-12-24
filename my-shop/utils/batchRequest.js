/**
 * 批量请求工具类
 * 用于优化相册页面性能，减少网络请求次数
 */

/**
 * 批量获取相册数据
 * @param {Object} params 请求参数
 * @param {Number} params.userId 用户ID
 * @param {Number} params.page 页码
 * @param {Number} params.size 每页大小
 * @param {String} params.sortType 排序类型
 * @param {String} params.keyword 关键词
 * @returns {Promise} 批量数据结果
 */
export const getAlbumDataBatch = (params) => {
	const {
		userId,
		page = 1,
		size = 10,
		sortType = 'comprehensive',
		priceAscending = true,
		keyword = '',
		startTime = '',
		endTime = '',
		categoryList = '',
		sourceList = ''
	} = params;

	const queryString = buildQueryString({
		page: String(page),
		size: String(size),
		sortType,
		priceAscending,
		keyword,
		startTime,
		endTime,
		categoryList,
		sourceList
	});

	return uni.request({
		url: `${getBaseUrl()}/batch/user/${userId}/album-data?${queryString}`,
		method: 'GET',
		showLoading: false,
		header: {
			'Authorization': `Bearer ${getAuthToken()}`
		}
	}).then(response => {
		const { data } = response;
		if (data && data.code === 200) {
			return data.data;
		}
		throw new Error(data?.message || '获取数据失败');
	});
};

function buildQueryString(query) {
	if (!query) return '';
	return Object.keys(query)
		.filter((key) => query[key] !== undefined && query[key] !== null)
		.map((key) => `${encodeURIComponent(key)}=${encodeURIComponent(String(query[key]))}`)
		.join('&');
}

/**
 * 获取基础URL
 */
function getBaseUrl() {
	// 从环境配置获取API基础地址
	try {
		const envConfig = require('@/config/env.js').default;
		return envConfig.baseURL;
	} catch (e) {
		console.error('获取API基础地址失败:', e);
		return 'http://127.0.0.1:9999/api';
	}
}

/**
 * 获取认证Token
 */
function getAuthToken() {
	try {
		return uni.getStorageSync('token') || '';
	} catch (e) {
		console.error('获取Token失败:', e);
		return '';
	}
}

/**
 * 批量数据解析工具
 * 将批量获取的数据解析为页面所需格式
 */
export class AlbumDataParser {
	/**
	 * 解析批量数据
	 * @param {Object} batchData 批量数据
	 * @returns {Object} 解析后的页面数据
	 */
	static parse(batchData) {
		return {
			// 用户信息
			userInfo: this.parseUserInfo(batchData.userProfile),
			
			// 商品列表
			products: this.parseProducts(batchData.products),
			
			// 分类树
			categoryTree: this.parseCategoryTree(batchData.categoryTree),
			
			// 动态统计
			dynamicStats: this.parseDynamicStats(batchData.dynamicStats),
			
			// 店铺信息
			shopHome: this.parseShopHome(batchData.shopHome),
			
			// 时间戳
			timestamp: batchData.timestamp
		};
	}

	/**
	 * 解析用户信息
	 */
	static parseUserInfo(userProfile) {
		if (!userProfile) return {};
		
		return {
			nickname: userProfile.nickname || '未登录',
			avatarUrl: userProfile.avatarUrl || userProfile.userAvatar || '',
			isVip: userProfile.isVip || false,
			hasWechatPay: userProfile.hasWechatPay || false,
			signature: userProfile.signature || '',
			albumVisibility: userProfile.albumVisibility || '所有人可见'
		};
	}

	/**
	 * 解析商品列表
	 */
	static parseProducts(productsData) {
		if (!productsData) return {
			products: [],
			total: 0,
			page: 1,
			size: 10
		};

		return {
			products: productsData.products || [],
			total: productsData.total || 0,
			page: productsData.page || 1,
			size: productsData.size || 10,
			totalPages: productsData.totalPages || 1
		};
	}

	/**
	 * 解析分类树
	 */
	static parseCategoryTree(categoryTree) {
		if (!categoryTree) return [];
		
		return Array.isArray(categoryTree) ? categoryTree : [];
	}

	/**
	 * 解析动态统计
	 */
	static parseDynamicStats(dynamicStats) {
		if (!dynamicStats) return {
			totalDynamicCount: 0,
			todayDynamicCount: 0
		};

		return {
			totalDynamicCount: dynamicStats.totalDynamicCount || 0,
			todayDynamicCount: dynamicStats.todayDynamicCount || 0
		};
	}

	/**
	 * 解析店铺信息
	 */
	static parseShopHome(shopHome) {
		if (!shopHome) return null;
		
		return {
			shopName: shopHome.shopName || '',
			shopLogo: shopHome.shopLogo || '',
			shopDescription: shopHome.shopDescription || '',
			shopStatus: shopHome.shopStatus || 1
		};
	}
}
