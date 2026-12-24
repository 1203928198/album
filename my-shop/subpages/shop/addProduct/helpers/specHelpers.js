/**
 * 规格列表 UI 归一化（兼容旧数据 checked/isChecked）
 * @param {Array} specList 原始规格列表
 * @returns {Array}
 */
export function normalizeSpecListForUI(specList) {
	if (!Array.isArray(specList)) return [];
	return specList
		.filter(Boolean)
		.map((spec) => {
			const children = Array.isArray(spec.children) ? spec.children : [];
			return {
				...spec,
				children: children
					.filter(Boolean)
					.map((child) => {
						const hasIsChecked = child.isChecked !== undefined && child.isChecked !== null;
						const isChecked = hasIsChecked ? !!child.isChecked : !!child.checked;
						return {
							...child,
							isChecked,
						};
					}),
			};
		});
}

/**
 * 将后端规格模板转换为规格列表格式
 * @param {Array} templateSpecs 模板规格数据
 * @returns {Array}
 */
export function convertTemplateToSpecList(templateSpecs) {
	if (!templateSpecs || templateSpecs.length === 0) return [];

	const specList = [];
	const firstItem = templateSpecs[0];

	const sizeRuleValues = new Set();
	const colorValues = new Set();

	templateSpecs.forEach(item => {
		if (item.specValue) {
			sizeRuleValues.add(item.specValue);
		}
		if (item.subSpecValue) {
			colorValues.add(item.subSpecValue);
		}
	});

	const isOldFormat = templateSpecs.some(item =>
		item.specName === "尺码" ||
		(item.specName && item.specName.includes("尺码"))
	);

	const sizeRuleTitle = isOldFormat ? "尺码" : (firstItem.specName || "规格");
	if (sizeRuleValues.size > 0) {
		specList.push({
			title: sizeRuleTitle,
			key: "rule",
			children: Array.from(sizeRuleValues).map(value => ({
				name: value,
				isChecked: false
			}))
		});
	}

	const colorTitle = firstItem.subSpecName || "颜色";
	if (colorValues.size > 0) {
		specList.push({
			title: colorTitle,
			key: "color",
			children: Array.from(colorValues).map(value => ({
				name: value,
				isChecked: false
			}))
		});
	}

	if (specList.length === 0) {
		specList.push(
			{ title: "规格", key: "rule", children: [] },
			{ title: "颜色", key: "color", children: [] }
		);
	}

	return specList;
}

/**
 * 将后端规格模板转换为规格明细格式
 * @param {Array} templateSpecs 模板规格数据
 * @returns {Array}
 */
export function convertTemplateToSpecDetailList(templateSpecs) {
	if (!templateSpecs || templateSpecs.length === 0) return [];

	return templateSpecs.map(item => {
		let specName = item.specName || "";
		if (specName === "尺码" || specName.includes("尺码")) {
			specName = "规格";
		} else if (!specName) {
			specName = "规格";
		}

		let subSpecName = item.subSpecName || "";
		if (!subSpecName) {
			subSpecName = "颜色";
		}

		return {
			specName,
			specValue: item.specValue || "",
			subSpecName,
			subSpecValue: item.subSpecValue || "",
			price: item.price || 0,
			price1: item.price1 || 0,
			price2: item.price2 || 0,
			price3: item.price3 || 0,
			price4: item.price4 || 0,
			stock: item.stock || 100,
			weight: item.weight || 0,
			image: parseImageField(item.image)
		};
	});
}

/**
 * 解析图片字段（兼容 JSON 字符串、数组、单字符串）
 * @param {*} image 图片字段
 * @returns {Array}
 */
export function parseImageField(image) {
	if (!image) return [];

	if (typeof image === 'string') {
		try {
			const parsed = JSON.parse(image);
			if (Array.isArray(parsed)) {
				return parsed;
			}
			return [image];
		} catch (e) {
			return [image];
		}
	}

	if (Array.isArray(image)) {
		return image;
	}

	return [];
}
