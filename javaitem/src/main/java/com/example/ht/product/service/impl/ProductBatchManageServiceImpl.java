package com.example.ht.product.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.common.ErrorCode;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.dto.batch.ProductBatchPriceRequest;
import com.example.ht.product.dto.batch.ProductBatchResultVO;
import com.example.ht.product.dto.batch.ProductBatchScheduleRequest;
import com.example.ht.product.dto.batch.ProductBatchTextRequest;
import com.example.ht.product.dto.batch.ProductBatchVisibilityRequest;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductSchedule;
import com.example.ht.product.entity.ProductSpec;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.mapper.ProductScheduleMapper;
import com.example.ht.product.mapper.ProductSpecMapper;
import com.example.ht.product.service.ProductBatchManageService;
import com.example.ht.product.service.ProductEsService;
import com.example.ht.product.service.ProductService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 商家端商品批量管理服务实现（50.1-7）
 *
 * <p><b>口径说明（以代码/实体为准，均为注释"口径待确认"之外的真实模型）：</b></p>
 * <ul>
 *   <li>五档价格列：price(售价)/price1(拿货)/price2(批发)/price3(打包)/price4(代发)，
 *       均为 varchar 文本列（支持 "10~20" 区间），另有 *_num 排序数值列（取区间最低值）。</li>
 *   <li>规格价格权威表：product_spec（每 SKU 行 price/price1~price4 数值列），
 *       另冗余在 sys_product.spec_detail_list JSON 中，本次批量改规格价两处同步维护。</li>
 *   <li>上下架：status 1-已发布（上架），2-已下架。批量上/下架复用既有
 *       batchPublishProducts / batchUnpublishProducts（含属主 SQL 防护、docIndex、统计联动）。</li>
 *   <li>"原价"不是落库字段（仅转存/同步阶段的来源价格概念）→ direction=setOriginal 不支持，直接拦截。</li>
 * </ul>
 *
 * @author ht
 * @since 2026-09-04
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProductBatchManageServiceImpl implements ProductBatchManageService {

    /** 商家端单次批量操作商品上限（50.1-7 拦截点①） */
    private static final int MAX_BATCH_IDS = 500;

    /** 调整金额/设定价的数值上限（含 2 位小数） */
    private static final BigDecimal MAX_PRICE_VALUE = new BigDecimal("99999999.99");

    /** 比例调整百分比上限（1000%，即 10 倍） */
    private static final BigDecimal MAX_RATIO_PERCENT = new BigDecimal("1000");

    /** 定时任务最长可预约时长（2 年） */
    private static final long MAX_SCHEDULE_HORIZON_DAYS = 730;

    private static final List<String> PRICE_COLUMNS =
            Arrays.asList("price", "price1", "price2", "price3", "price4");

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ProductMapper productMapper;
    private final ProductSpecMapper productSpecMapper;
    private final ProductScheduleMapper productScheduleMapper;
    private final ProductService productService;
    private final ProductEsService productEsService;

    @Override
    public ProductBatchResultVO batchGenerateCodes(Long userId,
            com.example.ht.product.dto.batch.ProductBatchCodeRequest request) {
        List<Long> ids = normalizeAndLimitIds(request.getProductIds());
        ProductBatchResultVO result = new ProductBatchResultVO();
        for (Product product : loadOwnProducts(userId, ids, result).values()) {
            try {
                int updated = productMapper.update(null, new LambdaUpdateWrapper<Product>()
                        .eq(Product::getId, product.getId()).eq(Product::getCreateUserId, userId)
                        .set(Product::getProductCode, com.example.ht.product.util.ProductCodeUtils.generate(product.getId()))
                        .set(Product::getUpdateTime, LocalDateTime.now()));
                if (updated == 1) result.addSuccess(product.getId());
                else result.addFail(product.getId(), "商品已变化，请刷新重试");
            } catch (Exception e) {
                log.error("批量生成货号失败 productId={}", product.getId(), e);
                result.addFail(product.getId(), "生成货号失败，请重试");
            }
        }
        syncActiveProductsToEsQuietly(result.getSuccessIds());
        return result.finish();
    }

    // ==================== 公共校验（拦截点） ====================

    private List<Long> normalizeAndLimitIds(List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "商品ID列表不能为空");
        }
        // 去重保序
        List<Long> ids = new ArrayList<>(new LinkedHashSet<>(productIds));
        if (ids.size() > MAX_BATCH_IDS) {
            throw new BusinessException(400, "批量操作商品数量超过上限，最多支持" + MAX_BATCH_IDS + "个商品");
        }
        return ids;
    }

    /**
     * 预检商品：存在、未逻辑删除、属主=当前商家；逐商品给出失败原因
     */
    private Map<Long, Product> loadOwnProducts(Long userId, List<Long> ids, ProductBatchResultVO result) {
        Map<Long, Product> found = new LinkedHashMap<>();
        if (ids.isEmpty()) {
            return found;
        }
        List<Product> products = productMapper.selectBatchIds(ids);
        Map<Long, Product> byId = new LinkedHashMap<>();
        for (Product p : products) {
            if (p != null) {
                byId.put(p.getId(), p);
            }
        }
        for (Long id : ids) {
            Product p = byId.get(id);
            if (p == null) {
                result.addFail(id, "商品不存在");
                continue;
            }
            if (p.getDeleted() != null && p.getDeleted() == 1) {
                result.addFail(id, "商品已删除，不能操作");
                continue;
            }
            if (!userId.equals(p.getCreateUserId())) {
                result.addFail(id, "无权操作该商品（非本人商品）");
                continue;
            }
            found.put(id, p);
        }
        return found;
    }

    // ==================== 1) 批量价格调整 ====================

    @Override
    public ProductBatchResultVO batchAdjustPrice(Long userId, ProductBatchPriceRequest request) {
        List<Long> ids = normalizeAndLimitIds(request.getProductIds());

        // 归一化并校验操作参数（非法值整体拒绝并返回可读原因）
        String mode = normalizeMode(request.getMode());
        String direction = normalizeDirection(request.getDirection(), mode);
        String scope = normalizeScope(request.getScope());
        List<String> targetColumns = normalizePriceField(request.getPriceField());
        BigDecimal value = validatePriceValue(mode, direction, request.getValue());
        boolean roundToTwo = request.getRoundToTwo() == null || Boolean.TRUE.equals(request.getRoundToTwo());

        ProductBatchResultVO result = new ProductBatchResultVO();
        Map<Long, Product> ownProducts = loadOwnProducts(userId, ids, result);

        boolean mainScope = "main".equals(scope) || "all".equals(scope);
        boolean specScope = "spec".equals(scope) || "all".equals(scope);

        for (Product product : ownProducts.values()) {
            try {
                boolean changed = false;
                if (mainScope) {
                    changed |= adjustProductMainPrices(product, mode, direction, value, roundToTwo, targetColumns);
                }
                if (specScope) {
                    changed |= adjustProductSpecPrices(product, mode, direction, value, roundToTwo, targetColumns);
                }
                if (!changed) {
                    result.addFail(product.getId(), "该商品未设置可调整的价格（此操作下无需改动）");
                    continue;
                }
                result.addSuccess(product.getId());
            } catch (BusinessException e) {
                result.addFail(product.getId(), e.getMessage());
            } catch (Exception e) {
                log.error("[批量改价] 商品处理异常 productId={}", product.getId(), e);
                result.addFail(product.getId(), "系统异常：" + e.getMessage());
            }
        }

        // 上架商品同步 ES（仅警告不影响事务；my-shop 列表/排序口径与 DB 保持一致）
        syncActiveProductsToEsQuietly(result.getSuccessIds());

        return result.finish();
    }

    /**
     * 主档价格调整：仅更新改动过的列与对应 *_num，避免整行更新。
     *
     * @return 是否发生实际改动
     */
    private boolean adjustProductMainPrices(Product product, String mode, String direction,
                                            BigDecimal value, boolean roundToTwo,
                                            List<String> targetColumns) {
        boolean changed = false;
        LocalDateTime now = LocalDateTime.now();
        LambdaUpdateWrapper<Product> wrapper = new LambdaUpdateWrapper<Product>()
                .eq(Product::getId, product.getId())
                .eq(Product::getCreateUserId, product.getCreateUserId());
        for (String column : targetColumns) {
            String raw = readMainPrice(product, column);
            // 金额/比例调整：无价格文本的档跳过；直接设定：无文本也跳过（不改写为空档）
            if (StrUtil.isBlank(raw)) {
                continue;
            }
            List<BigDecimal> parts = parsePriceText(raw);
            if (parts == null) {
                // 无法解析的价格文本（如"议价"）→ 抛业务异常，由外层转商品级拦截原因
                throw new BusinessException(400, "价格文本无法解析，无法调整（当前值：" + raw + "）");
            }
            List<BigDecimal> newParts = new ArrayList<>();
            for (BigDecimal base : parts) {
                newParts.add(roundValue(compute(base, mode, direction, value), roundToTwo));
            }
            String newText = joinPriceText(newParts);
            setMainPriceColumn(wrapper, column, newText, minNumeric(newText));
            writeMainPrice(product, column, newText);
            changed = true;
        }
        if (!changed) {
            return false;
        }
        wrapper.set(Product::getUpdateTime, now);
        int updated = productMapper.update(null, wrapper);
        if (updated <= 0) {
            throw new BusinessException(400, "价格更新失败（商品可能已被删除或无权操作）");
        }
        return true;
    }

    /**
     * 规格(SKU)价格调整：product_spec 行 + sys_product.spec_detail_list JSON 冗余同步维护
     */
    private boolean adjustProductSpecPrices(Product product, String mode, String direction,
                                            BigDecimal value, boolean roundToTwo,
                                            List<String> targetColumns) {
        List<ProductSpec> specs;
        try {
            specs = productSpecMapper.selectByProductId(product.getId());
        } catch (Exception e) {
            log.warn("[批量改价] 查询规格失败 productId={}", product.getId(), e);
            specs = new ArrayList<>();
        }
        if (specs == null || specs.isEmpty()) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        boolean specChanged = false;
        // 记录 (SKU索引 -> 列 -> 新值)，同时用于更新 JSON 冗余
        Map<Integer, Map<String, BigDecimal>> jsonChanges = new LinkedHashMap<>();
        for (int i = 0; i < specs.size(); i++) {
            ProductSpec spec = specs.get(i);
            Map<String, BigDecimal> rowChanges = new LinkedHashMap<>();
            for (String column : targetColumns) {
                BigDecimal base = readSpecPrice(spec, column);
                if (base == null) {
                    continue;
                }
                BigDecimal newVal = roundValue(compute(base, mode, direction, value), roundToTwo);
                if (newVal.compareTo(base) == 0) {
                    continue;
                }
                rowChanges.put(column, newVal);
            }
            if (rowChanges.isEmpty()) {
                continue;
            }
            LambdaUpdateWrapper<ProductSpec> specWrapper = new LambdaUpdateWrapper<ProductSpec>()
                    .eq(ProductSpec::getId, spec.getId());
            for (Map.Entry<String, BigDecimal> entry : rowChanges.entrySet()) {
                setSpecPriceColumn(specWrapper, entry.getKey(), entry.getValue());
            }
            specWrapper.set(ProductSpec::getUpdateTime, now);
            if (productSpecMapper.update(null, specWrapper) <= 0) {
                throw new BusinessException(400, "规格价格更新失败（SKU可能已被删除）");
            }
            jsonChanges.put(i, rowChanges);
            specChanged = true;
        }
        if (specChanged) {
            // 同步 sys_product.spec_detail_list JSON 冗余（顺序与 product_spec 一致）
            syncSpecDetailListJson(product, jsonChanges, now, roundToTwo);
        }
        return specChanged;
    }

    /**
     * 把 SKU 价格改动写回 sys_product.spec_detail_list JSON 冗余列
     */
    private void syncSpecDetailListJson(Product product, Map<Integer, Map<String, BigDecimal>> jsonChanges,
                                        LocalDateTime now, boolean roundToTwo) {
        String specJson = product.getSpecDetailList();
        if (StrUtil.isBlank(specJson)) {
            return;
        }
        try {
            JSONArray array = JSONUtil.parseArray(specJson);
            for (Map.Entry<Integer, Map<String, BigDecimal>> change : jsonChanges.entrySet()) {
                int index = change.getKey();
                if (index >= array.size()) {
                    continue;
                }
                JSONObject obj = array.getJSONObject(index);
                if (obj == null) {
                    continue;
                }
                for (Map.Entry<String, BigDecimal> col : change.getValue().entrySet()) {
                    if (obj.containsKey(col.getKey())) {
                        obj.set(col.getKey(), roundValue(col.getValue(), roundToTwo));
                    }
                }
            }
            String newJson = JSONUtil.toJsonStr(array);
            productMapper.update(null, new LambdaUpdateWrapper<Product>()
                    .eq(Product::getId, product.getId())
                    .set(Product::getSpecDetailList, newJson)
                    .set(Product::getUpdateTime, now));
        } catch (Exception e) {
            log.warn("[批量改价] spec_detail_list JSON 冗余同步失败 productId={}（不影响 product_spec 生效）",
                    product.getId(), e);
        }
    }

    // ==================== 价格计算工具 ====================

    /**
     * mode: amount-金额 / ratio-比例 / set-直接设定
     * direction: increase / decrease / set
     */
    private BigDecimal compute(BigDecimal base, String mode, String direction, BigDecimal value) {
        switch (mode) {
            case "set":
                // 直接设定（0 也允许：清价/免费场景，口径待产品确认是否允许 0）
                return value;
            case "amount":
                if ("decrease".equals(direction)) {
                    BigDecimal r = base.subtract(value);
                    return r.compareTo(BigDecimal.ZERO) > 0 ? r : BigDecimal.ZERO;
                }
                return base.add(value);
            case "ratio": {
                BigDecimal delta = base.multiply(value)
                        .divide(new BigDecimal("100"), 8, RoundingMode.HALF_UP);
                if ("decrease".equals(direction)) {
                    BigDecimal r = base.subtract(delta);
                    return r.compareTo(BigDecimal.ZERO) > 0 ? r : BigDecimal.ZERO;
                }
                return base.add(delta);
            }
            default:
                throw new BusinessException(400, "不支持的调整方式：" + mode);
        }
    }

    private BigDecimal roundValue(BigDecimal v, boolean roundToTwo) {
        if (roundToTwo) {
            return v.setScale(2, RoundingMode.HALF_UP);
        }
        // 口径待确认：roundToTwo=false 时去掉小数（向下取整），与转存规则"去掉小数点后两位"一致
        return v.setScale(0, RoundingMode.DOWN);
    }

    /**
     * 解析价格文本：支持单值 "12.5" 与区间 "10~20"（兼容 "10-20"）。
     *
     * @return 拆分后的数值列表；无法解析返回 null
     */
    private List<BigDecimal> parsePriceText(String raw) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            if (text.contains("~")) {
                List<BigDecimal> parts = new ArrayList<>();
                for (String part : text.split("~")) {
                    parts.add(new BigDecimal(part.trim()));
                }
                return parts;
            }
            // 兼容以 "-" 连接的区间写法（价格文本中 "-" 视为区间分隔）
            if (text.contains("-") && text.indexOf("-") > 0) {
                String[] split = text.split("-");
                if (split.length == 2) {
                    return Arrays.asList(new BigDecimal(split[0].trim()), new BigDecimal(split[1].trim()));
                }
            }
            return new ArrayList<>(java.util.Collections.singletonList(new BigDecimal(text)));
        } catch (Exception e) {
            return null;
        }
    }

    private String joinPriceText(List<BigDecimal> parts) {
        if (parts == null || parts.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                sb.append("~");
            }
            sb.append(parts.get(i).toPlainString());
        }
        return sb.toString();
    }

    private BigDecimal minNumeric(String priceText) {
        List<BigDecimal> parts = parsePriceText(priceText);
        if (parts == null || parts.isEmpty()) {
            return BigDecimal.ZERO;
        }
        BigDecimal min = parts.get(0);
        for (BigDecimal p : parts) {
            if (p.compareTo(min) < 0) {
                min = p;
            }
        }
        return min;
    }

    private String readMainPrice(Product product, String column) {
        switch (column) {
            case "price": return product.getPrice();
            case "price1": return product.getPrice1();
            case "price2": return product.getPrice2();
            case "price3": return product.getPrice3();
            case "price4": return product.getPrice4();
            default: return null;
        }
    }

    private void writeMainPrice(Product product, String column, String value) {
        switch (column) {
            case "price": product.setPrice(value); break;
            case "price1": product.setPrice1(value); break;
            case "price2": product.setPrice2(value); break;
            case "price3": product.setPrice3(value); break;
            case "price4": product.setPrice4(value); break;
            default: break;
        }
    }

    private BigDecimal readSpecPrice(ProductSpec spec, String column) {
        switch (column) {
            case "price": return spec.getPrice();
            case "price1": return spec.getPrice1();
            case "price2": return spec.getPrice2();
            case "price3": return spec.getPrice3();
            case "price4": return spec.getPrice4();
            default: return null;
        }
    }

    /**
     * 主档价格文本/数值列的条件更新（列名→类型化 setter）
     */
    private void setMainPriceColumn(LambdaUpdateWrapper<Product> wrapper, String column,
                                    String priceText, BigDecimal priceNum) {
        switch (column) {
            case "price":
                wrapper.set(Product::getPrice, priceText);
                wrapper.set(Product::getPriceNum, priceNum);
                break;
            case "price1":
                wrapper.set(Product::getPrice1, priceText);
                wrapper.set(Product::getPrice1Num, priceNum);
                break;
            case "price2":
                wrapper.set(Product::getPrice2, priceText);
                wrapper.set(Product::getPrice2Num, priceNum);
                break;
            case "price3":
                wrapper.set(Product::getPrice3, priceText);
                wrapper.set(Product::getPrice3Num, priceNum);
                break;
            case "price4":
                wrapper.set(Product::getPrice4, priceText);
                wrapper.set(Product::getPrice4Num, priceNum);
                break;
            default:
                break;
        }
    }

    /**
     * 规格(SKU)价格列的条件更新（列名→类型化 setter）
     */
    private void setSpecPriceColumn(LambdaUpdateWrapper<ProductSpec> wrapper, String column, BigDecimal value) {
        switch (column) {
            case "price": wrapper.set(ProductSpec::getPrice, value); break;
            case "price1": wrapper.set(ProductSpec::getPrice1, value); break;
            case "price2": wrapper.set(ProductSpec::getPrice2, value); break;
            case "price3": wrapper.set(ProductSpec::getPrice3, value); break;
            case "price4": wrapper.set(ProductSpec::getPrice4, value); break;
            default: break;
        }
    }

    // ==================== 2) 批量文案调整 ====================

    @Override
    public ProductBatchResultVO batchUpdateText(Long userId, ProductBatchTextRequest request) {
        List<Long> ids = normalizeAndLimitIds(request.getProductIds());

        String field = normalizeTextField(request.getField());
        String action = normalizeTextAction(request.getAction());
        String value = request.getValue();
        String oldValue = request.getOldValue();

        if ("prepend".equals(action) || "append".equals(action)) {
            if (StrUtil.isBlank(value)) {
                throw new BusinessException(400, "前缀/后缀追加文案 value 不能为空");
            }
        }
        if ("replaceAll".equals(action) && StrUtil.isNotBlank(oldValue) && value == null) {
            throw new BusinessException(400, "替换文案 value 不能为空");
        }

        ProductBatchResultVO result = new ProductBatchResultVO();
        Map<Long, Product> ownProducts = loadOwnProducts(userId, ids, result);
        LocalDateTime now = LocalDateTime.now();

        for (Product product : ownProducts.values()) {
            try {
                String original = readTextField(product, field);
                String base = original == null ? "" : original;
                String newValue;
                if ("prepend".equals(action)) {
                    newValue = value + base;
                } else if ("append".equals(action)) {
                    newValue = base + value;
                } else {
                    // replaceAll：传 oldValue 做"出现替换"，否则整字段替换（value 可空=清空）
                    if (StrUtil.isNotBlank(oldValue)) {
                        newValue = base.replace(oldValue, value == null ? "" : value);
                    } else {
                        newValue = value == null ? "" : value;
                    }
                }
                // 字段长度校验（以数据库列定义为准）
                String lengthReason = checkFieldLength(field, newValue);
                if (lengthReason != null) {
                    result.addFail(product.getId(), lengthReason);
                    continue;
                }
                // 商品名称不允许被清空（防止整字段替换误清空名称）
                if ("name".equals(field) && newValue.isEmpty()) {
                    result.addFail(product.getId(), "商品名称不能为空，已拦截（如需清空请用其它字段）");
                    continue;
                }
                LambdaUpdateWrapper<Product> wrapper = new LambdaUpdateWrapper<Product>()
                        .eq(Product::getId, product.getId())
                        .eq(Product::getCreateUserId, product.getCreateUserId());
                setTextFieldColumn(wrapper, field, newValue);
                wrapper.set(Product::getUpdateTime, now);
                if (productMapper.update(null, wrapper) <= 0) {
                    result.addFail(product.getId(), "文案更新失败（商品可能已被删除或无权操作）");
                    continue;
                }
                result.addSuccess(product.getId());
            } catch (BusinessException e) {
                result.addFail(product.getId(), e.getMessage());
            } catch (Exception e) {
                log.error("[批量改文案] 商品处理异常 productId={}", product.getId(), e);
                result.addFail(product.getId(), "系统异常：" + e.getMessage());
            }
        }

        syncActiveProductsToEsQuietly(result.getSuccessIds());
        return result.finish();
    }

    /**
     * 文案字段 -> sys_product 列；不存在的字段（如 friendCopy）直接拦截并说明字段缺口
     */
    private String normalizeTextField(String field) {
        if (field == null) {
            throw new BusinessException(400, "文案字段 field 不能为空");
        }
        String f = field.trim().toLowerCase();
        switch (f) {
            case "name": return "name";
            case "description": return "description";
            case "productcode":
            case "product_code":
            case "货号": return "productCode";
            case "barcode":
            case "条形码": return "barcode";
            default:
                throw new BusinessException(400,
                        "不支持的文案字段：" + field
                                + "（仅支持 name/description/productCode/barcode；"
                                + "字段缺口：friendCopy/好友文案 不是商品落库字段，待产品确认）");
        }
    }

    private String normalizeTextAction(String action) {
        if (action == null) {
            throw new BusinessException(400, "操作类型 action 不能为空");
        }
        switch (action.trim().toLowerCase()) {
            case "replaceall":
            case "fullreplace":
            case "replace":
                return "replaceAll";
            case "prepend":
            case "prefix":
                return "prepend";
            case "append":
            case "suffix":
                return "append";
            default:
                throw new BusinessException(400, "不支持的操作类型：" + action + "（仅支持 replaceAll/prepend/append）");
        }
    }

    private String readTextField(Product product, String field) {
        switch (field) {
            case "name": return product.getName();
            case "description": return product.getDescription();
            case "productCode": return product.getProductCode();
            case "barcode": return product.getBarcode();
            default: return null;
        }
    }

    /**
     * 文案字段条件更新（内部字段键→类型化 setter）
     */
    private void setTextFieldColumn(LambdaUpdateWrapper<Product> wrapper, String field, String value) {
        switch (field) {
            case "name": wrapper.set(Product::getName, value); break;
            case "description": wrapper.set(Product::getDescription, value); break;
            case "productCode": wrapper.set(Product::getProductCode, value); break;
            case "barcode": wrapper.set(Product::getBarcode, value); break;
            default: break;
        }
    }

    private String checkFieldLength(String field, String value) {
        int max = Integer.MAX_VALUE;
        String label = field;
        switch (field) {
            case "name":
                max = 200;
                label = "名称";
                break;
            case "productCode":
                max = 100;
                label = "货号";
                break;
            case "barcode":
                max = 100;
                label = "条形码";
                break;
            default:
                break;
        }
        if (value != null && value.length() > max) {
            return label + "长度超过上限（" + max + "字符），已拦截";
        }
        return null;
    }

    // ==================== 3) 批量可见性（复用 batchSetViewer 执行体） ====================

    @Override
    public ProductBatchResultVO batchUpdateVisibility(Long userId, ProductBatchVisibilityRequest request) {
        List<Long> ids = normalizeAndLimitIds(request.getProductIds());
        if (request.getVisible() == null || (request.getVisible() != 0 && request.getVisible() != 1)) {
            throw new BusinessException(400, "可见性 visible 仅支持 0-所有人可见 / 1-仅自己可见");
        }
        String viewerText = request.getVisible() == 0 ? "所有人可见" : "仅自己可见";

        ProductBatchResultVO result = new ProductBatchResultVO();
        Map<Long, Product> ownProducts = loadOwnProducts(userId, ids, result);
        List<Long> validIds = new ArrayList<>(ownProducts.keySet());
        if (!validIds.isEmpty()) {
            try {
                Map<String, Object> inner = productService.batchSetViewer(validIds, viewerText, userId);
                int failedCount = inner.get("failedCount") == null ? 0 : ((Number) inner.get("failedCount")).intValue();
                if (failedCount > 0) {
                    Object failedObj = inner.get("failedIds");
                    if (failedObj instanceof List) {
                        for (Object o : (List<?>) failedObj) {
                            if (o == null) {
                                continue;
                            }
                            result.addFail(Long.valueOf(o.toString()), "可见性更新失败（商品可能已被删除）");
                        }
                    }
                }
            } catch (Exception e) {
                log.error("[批量可见性] batchSetViewer 失败 userId={}, ids={}", userId, validIds, e);
                for (Long id : validIds) {
                    result.addFail(id, "可见性更新失败：" + e.getMessage());
                }
            }
        }
        // 成功 = 请求中通过预检且未在内层执行失败的商品
        Set<Long> failedIdSet = new LinkedHashSet<>(result.getFailedIds());
        for (Long id : ids) {
            if (!failedIdSet.contains(id)) {
                result.addSuccess(id);
            }
        }
        return result.finish();
    }

    // ==================== 4) 批量登记定时上/下架（待执行记录） ====================

    @Override
    public ProductBatchResultVO batchScheduleProducts(Long userId, ProductBatchScheduleRequest request) {
        List<Long> ids = normalizeAndLimitIds(request.getProductIds());
        Integer action = normalizeScheduleAction(request.getAction());
        LocalDateTime executeTime = parseExecuteTime(request.getExecuteTime());

        ProductBatchResultVO result = new ProductBatchResultVO();
        Map<Long, Product> ownProducts = loadOwnProducts(userId, ids, result);

        // 预取当前用户未执行的定时任务（product+action），用于防重复登记
        Set<String> pendingKeys = new LinkedHashSet<>();
        List<ProductSchedule> pending = productScheduleMapper.selectList(
                new LambdaQueryWrapper<ProductSchedule>()
                        .eq(ProductSchedule::getUserId, userId)
                        .in(ProductSchedule::getStatus, 0, 1));
        for (ProductSchedule s : pending) {
            pendingKeys.add(s.getProductId() + ":" + s.getAction());
        }

        LocalDateTime now = LocalDateTime.now();
        for (Product product : ownProducts.values()) {
            String key = product.getId() + ":" + action;
            if (pendingKeys.contains(key)) {
                result.addFail(product.getId(), "该商品已存在未执行的定时任务（重复登记被拦截）");
                continue;
            }
            ProductSchedule schedule = new ProductSchedule();
            schedule.setProductId(product.getId());
            schedule.setUserId(userId);
            schedule.setAction(action);
            schedule.setExecuteTime(executeTime);
            schedule.setStatus(0);
            schedule.setCreateTime(now);
            schedule.setUpdateTime(now);
            try {
                productScheduleMapper.insert(schedule);
                pendingKeys.add(key);
                result.addSuccess(product.getId());
            } catch (Exception e) {
                log.error("[批量定时] 写入定时任务失败 productId={}", product.getId(), e);
                result.addFail(product.getId(), "写入定时任务失败：" + e.getMessage());
            }
        }
        return result.finish();
    }

    private Integer normalizeScheduleAction(String action) {
        if (action == null) {
            throw new BusinessException(400, "定时动作 action 不能为空");
        }
        String a = action.trim().toLowerCase();
        if ("publish".equals(a) || "up".equals(a) || "1".equals(a) || "上架".equals(a)) {
            return ProductSchedule.ACTION_PUBLISH;
        }
        if ("unpublish".equals(a) || "down".equals(a) || "2".equals(a) || "下架".equals(a)) {
            return ProductSchedule.ACTION_UNPUBLISH;
        }
        throw new BusinessException(400, "不支持的定时动作：" + action + "（仅支持 publish/unpublish）");
    }

    private LocalDateTime parseExecuteTime(String executeTime) {
        if (StrUtil.isBlank(executeTime)) {
            throw new BusinessException(400, "计划执行时间 executeTime 不能为空");
        }
        LocalDateTime time;
        try {
            time = LocalDateTime.parse(executeTime.trim(), DATE_TIME_FORMATTER);
        } catch (DateTimeParseException e) {
            throw new BusinessException(400, "计划执行时间格式错误，应为 yyyy-MM-dd HH:mm:ss");
        }
        LocalDateTime now = LocalDateTime.now();
        if (!time.isAfter(now)) {
            throw new BusinessException(400, "计划执行时间必须晚于当前时间");
        }
        if (time.isAfter(now.plusDays(MAX_SCHEDULE_HORIZON_DAYS))) {
            throw new BusinessException(400, "计划执行时间不能超过" + MAX_SCHEDULE_HORIZON_DAYS + "天");
        }
        return time;
    }

    // ==================== 参数归一化 ====================

    private String normalizeMode(String mode) {
        if (mode == null) {
            throw new BusinessException(400, "调整方式 mode 不能为空");
        }
        switch (mode.trim().toLowerCase()) {
            case "amount":
            case "fixed":
                return "amount";
            case "ratio":
            case "percent":
                return "ratio";
            case "set":
            case "uniform":
                return "set";
            default:
                throw new BusinessException(400,
                        "不支持的调整方式：" + mode + "（仅支持 amount(fixed)/ratio(percent)/set(uniform)）");
        }
    }

    private String normalizeDirection(String direction, String mode) {
        if (direction == null) {
            throw new BusinessException(400, "调整方向 direction 不能为空");
        }
        String d = direction.trim().toLowerCase();
        if ("increase".equals(d) || "add".equals(d) || "加价".equals(d)) {
            return "increase";
        }
        if ("decrease".equals(d) || "subtract".equals(d) || "减价".equals(d)) {
            return "decrease";
        }
        if ("set".equals(d) && "set".equals(mode)) {
            return "set";
        }
        if ("setoriginal".equals(d.replace("_", "")) || "setoriginal".equals(d)) {
            throw new BusinessException(400,
                    "direction=setOriginal 暂不支持：商品模型无独立\"原价\"列"
                            + "（\"原价\"仅为转存/同步阶段的来源价格概念），字段缺口待产品确认后另行实现");
        }
        throw new BusinessException(400, "不支持的调整方向：" + direction
                + "（仅支持 increase/add、decrease/subtract，或 mode=set 时传 set）");
    }

    private String normalizeScope(String scope) {
        String s = scope == null ? "main" : scope.trim().toLowerCase();
        switch (s) {
            case "main":
            case "spec":
            case "all":
                return s;
            default:
                throw new BusinessException(400, "scope 仅支持 main(主档)/spec(规格)/all(都调整)，收到：" + scope);
        }
    }

    private List<String> normalizePriceField(String priceField) {
        String f = priceField == null ? "price" : priceField.trim().toLowerCase();
        switch (f) {
            case "price": return java.util.Collections.singletonList("price");
            case "price1": return java.util.Collections.singletonList("price1");
            case "price2": return java.util.Collections.singletonList("price2");
            case "price3": return java.util.Collections.singletonList("price3");
            case "price4": return java.util.Collections.singletonList("price4");
            case "all": return new ArrayList<>(PRICE_COLUMNS);
            default:
                throw new BusinessException(400,
                        "priceField 仅支持 price/price1/price2/price3/price4/all，收到：" + priceField);
        }
    }

    private BigDecimal validatePriceValue(String mode, String direction, BigDecimal value) {
        if (value == null) {
            throw new BusinessException(400, "调整值 value 不能为空");
        }
        // 非法数值
        if (value.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(400, "调整值不能为负数");
        }
        if ("amount".equals(mode) || "ratio".equals(mode)) {
            // 金额/比例只支持正数（increase/decrease 方向由 direction 表达）
            if (value.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessException(400, "金额/比例调整值必须大于 0");
            }
            if ("ratio".equals(mode) && value.compareTo(MAX_RATIO_PERCENT) > 0) {
                throw new BusinessException(400, "比例调整值超出上限（最大 " + MAX_RATIO_PERCENT + "%）");
            }
            if ("amount".equals(mode) && value.compareTo(MAX_PRICE_VALUE) > 0) {
                throw new BusinessException(400, "金额调整值超出上限（最大 " + MAX_PRICE_VALUE + " 元）");
            }
        } else if ("set".equals(mode)) {
            if (value.compareTo(MAX_PRICE_VALUE) > 0) {
                throw new BusinessException(400, "设定价格超出上限（最大 " + MAX_PRICE_VALUE + " 元）");
            }
        }
        return value;
    }

    // ==================== 联动：上架商品价格/文案变更同步 ES ====================

    private void syncActiveProductsToEsQuietly(List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return;
        }
        try {
            List<Product> products = productMapper.selectBatchIds(productIds);
            if (products == null || products.isEmpty()) {
                return;
            }
            List<Product> active = products.stream()
                    .filter(p -> p != null && Integer.valueOf(1).equals(p.getStatus()))
                    .collect(Collectors.toList());
            if (active.isEmpty()) {
                return;
            }
            productEsService.syncProducts(active);
            log.info("[批量管理] ES同步完成, 数量: {}", active.size());
        } catch (Exception e) {
            log.warn("[批量管理] ES同步失败(不影响数据库事务): ids={}, error={}", productIds, e.getMessage(), e);
        }
    }
}
