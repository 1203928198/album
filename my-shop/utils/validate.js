/**
 * 验证中国大陆身份证号码
 * @param {string} idCard 身份证号码
 * @returns {boolean} 是否有效
 */
export function validateIdCard(idCard) {
	// 基本格式校验
	const reg = /^[1-9]\d{5}(18|19|20)\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])\d{3}[\dXx]$/;
	if (!reg.test(idCard)) {
		return false;
	}

	// 校验码验证
	const factor = [7, 9, 10, 5, 8, 4, 2, 1, 6, 3, 7, 9, 10, 5, 8, 4, 2];
	const parity = ['1', '0', 'X', '9', '8', '7', '6', '5', '4', '3', '2'];
	let sum = 0;

	for (let i = 0; i < 17; i++) {
		sum += parseInt(idCard.charAt(i)) * factor[i];
	}

	const lastChar = idCard.charAt(17).toUpperCase();
	return parity[sum % 11] === lastChar;
}

/**
 * 验证手机号码
 * @param {string} phone 手机号码
 * @returns {boolean} 是否有效
 */
export function validatePhone(phone) {
	// 简单验证: 1开头，11位数字
	// const reg = /^1[3-9]\d{9}$/;

	// 更严格的验证: 支持所有最新的手机号段
	const reg = /^1(3[0-9]|4[01456879]|5[0-35-9]|6[2567]|7[0-8]|8[0-9]|9[0-35-9])\d{8}$/;
	return reg.test(phone);
}

/**
 * 验证姓名（中文或英文）
 * @param {string} name 姓名
 * @returns {boolean} 是否有效
 */
export function validateName(name) {
	// 中文姓名: 2-4个汉字
	// 英文姓名: 允许空格、点和单引号
	const reg = /^([\u4e00-\u9fa5]{2,4}|[a-zA-Z\s\.']{2,50})$/;
	return reg.test(name);
}

/**
 * 验证地址
 * @param {string} address 地址
 * @returns {boolean} 是否有效
 */
export function validateAddress(address) {
	// 简单验证: 至少5个字符
	return address && address.length >= 5;
}
/**
 * 验证统一社会信用代码
 * @param {string} code 统一社会信用代码
 * @returns {boolean} 是否有效
 */
export function validateCreditCode(code) {
	// 基础格式校验：18位，包含数字和大写字母
	const reg = /^[0-9A-Z]{18}$/;
	if (!reg.test(code)) {
		return false;
	}

	// 更严格的校验逻辑可以在这里添加
	// ...

	return true;
}
/**
 * 格式化相对时间
 * @param {Date|string} updateTime 更新时间
 * @returns {string} 格式化后的时间字符串
 */
export function formatRelativeTimePrecise(updateTime) {
	if (!updateTime) return '';
	const updateDate = new Date(updateTime);
	const now = new Date();
	const diffInMs = now - updateDate;
	const diffInSeconds = Math.floor(diffInMs / 1000);
	const diffInMinutes = Math.floor(diffInSeconds / 60);
	const diffInHours = Math.floor(diffInMinutes / 60);
	const diffInDays = Math.floor(diffInHours / 24);
	const diffInMonths = Math.floor(diffInDays / 30);
	const diffInYears = Math.floor(diffInDays / 365);

	if (diffInSeconds < 10) {
		return '刚刚发布';
	} else if (diffInSeconds < 60) {
		return `${diffInSeconds}秒前`;
	} else if (diffInMinutes === 1) {
		return '1分钟前';
	} else if (diffInMinutes < 60) {
		return `${diffInMinutes}分钟前`;
	} else if (diffInHours === 1) {
		return '1小时前';
	} else if (diffInHours < 24) {
		return `${diffInHours}小时前`;
	} else if (diffInDays === 1) {
		return '1天前';
	} else if (diffInDays < 30) {
		return `${diffInDays}天前`;
	} else if (diffInMonths === 1) {
		return '1个月前';
	} else if (diffInMonths < 12) {
		return `${diffInMonths}个月前`;
	} else if (diffInYears === 1) {
		return '1年前';
	} else {
		return `${diffInYears}年前`;
	}
}
/**
 * 格式化相对时间
 * @param {Date|string} updateTime 更新时间
 * @returns {string} 格式化后的时间字符串
 */
export function formatRelativeDayPrecise(updateTime) {
	if (!updateTime) return '';
	const updateDate = new Date(updateTime);
	const now = new Date();

	// 重置时间为0点，便于计算天数差异
	const todayStart = new Date(now.getFullYear(), now.getMonth(), now.getDate());
	const updateDayStart = new Date(updateDate.getFullYear(), updateDate.getMonth(), updateDate.getDate());

	const diffInMs = now - updateDate;
	const diffInSeconds = Math.floor(diffInMs / 1000);
	const diffInMinutes = Math.floor(diffInSeconds / 60);
	const diffInHours = Math.floor(diffInMinutes / 60);
	const diffInDays = Math.floor((todayStart - updateDayStart) / (1000 * 60 * 60 * 24));

	if (diffInHours < 24 && diffInDays === 0) {
		// 今天
		return `今天`;
	} else if (diffInDays === 1) {
		// 昨天
		return `昨天`;
	} else if (diffInDays < 7) {
		// 一周内
		return `${diffInDays}天前`;
	} else if (diffInDays < 14) {
		// 两周内
		const weeks = Math.floor(diffInDays / 7);
		return `${weeks}周前`;
	} else {
		// 超过两周，显示具体日期
		const month = (updateDate.getMonth() + 1).toString().padStart(2, '0');
		const day = updateDate.getDate().toString().padStart(2, '0');
		const year = updateDate.getFullYear();
		const currentYear = now.getFullYear();
		// 如果不是本年，显示年月日；否则只显示月日
		if (year !== currentYear) {
			return `${year}-${month}-${day}`;
		} else {
			return `${month}-${day}`;
		}
	}
}

/**
 * 格式化时间为HH:mm格式
 * @param {Date} date 日期对象
 * @returns {string} 格式化的时间字符串
 */
function formatTime(date) {
	const hours = date.getHours().toString().padStart(2, '0');
	const minutes = date.getMinutes().toString().padStart(2, '0');
	return `${hours}:${minutes}`;
}
export function parseSpec(specList) {
	try {
		// 1. 处理null或undefined
		if (specList == null) return [];

		// 2. 如果已经是数组，直接返回
		if (Array.isArray(specList)) {
			return specList;
		}

		// 3. 如果是字符串，进行处理
		if (typeof specList === 'string') {
			// 修复常见的引号问题
			let fixedString = specList
				.replace(/＂/g, '"') // 中文全角引号 -> 英文引号
				.replace(/"/g, '"') // 中文半角引号 -> 英文引号
				.replace(/'/g, '"') // 单引号 -> 双引号
				.replace(/\\"/g, '"') // 转义引号 -> 普通引号
				.trim();

			// 移除可能的多余外层引号
			if (fixedString.startsWith('"') && fixedString.endsWith('"')) {
				fixedString = fixedString.slice(1, -1);
			}

			// 检查是否是JSON数组格式
			if (fixedString.startsWith('[') && fixedString.endsWith(']')) {
				return JSON.parse(fixedString);
			}

			// 如果不是数组格式，尝试按逗号分割
			if (fixedString.includes(',')) {
				return fixedString.split(',').map(item => item.trim().replace(/^["']|["']$/g, ''));
			}

			// 如果是单个项目，返回数组
			if (fixedString) {
				return [fixedString.replace(/^["']|["']$/g, '')];
			}

			return [];
		}

		// 4. 其他类型返回空数组
		return [];
	} catch (error) {
		console.warn('解析specList失败，使用空数组:', error);
		return [];
	}
}
// 颜色，尺码
export function transformSpecData(specData) {
	try {
		// 如果已经是数组，直接使用
		let specs = specData;
		if (typeof specData === 'string') {
			try {
				specs = JSON.parse(specData);
			} catch (e) {
				console.error('解析规格数据失败:', e);
				return [];
			}
		}

		if (!Array.isArray(specs) || specs.length === 0) {
			return [];
		}

		const result = {};

		// 遍历所有规格
		specs.forEach(item => {
			// 获取规格值
			const ruleValue = item.specValue || '';
			const colorValue = item.subSpecValue || '';
			const specName = item.specName || '';
			const subSpecName = item.subSpecName || '';

			// 智能判断哪个是颜色，哪个是尺码
			let colorKey, sizeValue;

			// 根据规格名判断
			if (specName.includes('颜色') || subSpecName.includes('颜色')) {
				// specName 是颜色
				if (specName.includes('颜色')) {
					colorKey = ruleValue;
					sizeValue = colorValue;
				}
				// subSpecName 是颜色
				else if (subSpecName.includes('颜色')) {
					colorKey = colorValue;
					sizeValue = ruleValue;
				}
			}
			// 根据值内容判断（如果名称不明确）
			else if (!ruleValue && colorValue) {
				// 只有颜色值，没有规则值
				colorKey = colorValue;
				sizeValue = '默认';
			} else if (ruleValue && !colorValue) {
				// 只有规则值，没有颜色值
				colorKey = '默认';
				sizeValue = ruleValue;
			} else if (ruleValue && colorValue) {
				// 两个都有值，默认 specValue 是规则，subSpecValue 是颜色
				colorKey = colorValue;
				sizeValue = ruleValue;
			} else {
				// 两者都无，跳过
				return;
			}

			// 处理空值
			if (!colorKey) colorKey = '默认';
			if (!sizeValue) sizeValue = '默认';


			// 初始化颜色分组
			if (!result[colorKey]) {
				result[colorKey] = {
					name: colorKey,
					images: processImageData(item.image),
					sizes: []
				};
			}

			// 添加尺码信息
			// 库存：空/非法保持 null（视为不限），勿用 || 0，否则会误判「无货」并禁用购买
			const rawStock = item.stock;
			let stock = null;
			if (rawStock !== null && rawStock !== undefined && String(rawStock).trim() !== '') {
				const parsedStock = parseInt(rawStock, 10);
				stock = Number.isFinite(parsedStock) ? parsedStock : null;
			}
			result[colorKey].sizes.push({
				size: sizeValue,
				price: parseFloat(item.price) || 0,
				price1: parseFloat(item.price1) || 0,
				price2: parseFloat(item.price2) || 0,
				price3: parseFloat(item.price3) || 0,
				price4: parseFloat(item.price4) || 0,
				stock,
				images: processImageData(item.image)
			});
		});

		// 转换结果数组
		const resultArray = Object.values(result);


		return resultArray;
	} catch (error) {
		console.error('解析规格数据失败:', error, specData);
		return [];
	}
}

// 处理图片数据（独立函数）
function processImageData(imageData) {
	if (!imageData) return [];

	// 如果是字符串，尝试解析
	if (typeof imageData === 'string') {
		try {
			// 先去除可能的引号
			let cleaned = imageData.trim();
			if (cleaned.startsWith('"') && cleaned.endsWith('"')) {
				cleaned = cleaned.slice(1, -1);
			}
			if (cleaned.startsWith("'") && cleaned.endsWith("'")) {
				cleaned = cleaned.slice(1, -1);
			}

			// 尝试解析为JSON
			try {
				const parsed = JSON.parse(cleaned);
				if (Array.isArray(parsed)) {
					return [...new Set(parsed.filter(img => img && typeof img === 'string'))];
				} else if (typeof parsed === 'string') {
					return [parsed];
				}
			} catch {
				// 如果不是JSON，可能是逗号分隔的字符串
				if (cleaned.includes(',')) {
					const parts = cleaned.split(',').map(p => p.trim());
					return [...new Set(parts.filter(img => img && img.length > 0))];
				}
				// 或者是单个图片URL
				else if (cleaned) {
					return [cleaned];
				}
			}
		} catch (e) {
			console.warn('处理图片数据失败:', e);
		}

		// 如果上述都失败，返回原字符串作为数组
		return imageData.trim() ? [imageData.trim()] : [];
	}

	// 如果是数组，直接使用并去重
	if (Array.isArray(imageData)) {
		return [...new Set(imageData.filter(img => img && typeof img === 'string'))];
	}

	// 其他类型返回空数组
	return [];
}
export default {
	validateIdCard,
	validatePhone,
	validateName,
	validateAddress,
	validateCreditCode,
	formatRelativeTimePrecise,
	parseSpec,
	formatRelativeDayPrecise,
	transformSpecData
};