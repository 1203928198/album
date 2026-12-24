package com.example.ht.product.service;

import cn.hutool.json.JSONUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import com.example.ht.customertag.mapper.CustomerTagMemberMapper;
import com.example.ht.product.dto.ProductRequest;
import com.example.ht.product.entity.Product;
import com.example.ht.product.util.CartPriceUtils;
import com.example.ht.exception.BusinessException;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;

@Service
@Slf4j
@AllArgsConstructor
public class ProductPriceService {

    private static final Pattern RANGE_PATTERN = Pattern.compile("^\\d+(\\.\\d+)?\\s*[~\\-至]\\s*\\d+(\\.\\d+)?$");

    private final CustomerTagMemberMapper customerTagMemberMapper;

    /**
     * 为商品列表计算显示价格（支持范围价格）
     */
    public void calculateDisplayPrices(List<Product> products, Long currentUserId) {
        if (products == null || products.isEmpty()) {
            return;
        }

        PriceContext context = new PriceContext(currentUserId, customerTagMemberMapper);

        for (Product product : products) {
            PriceDisplayInfo priceInfo = calculateDisplayPriceForList(product, currentUserId, context);

            product.setDisplayPrice(priceInfo.getDisplayPrice());
            product.setDisplayPriceLabel(priceInfo.getDisplayLabel());
            product.setDisplayPriceNum(priceInfo.getDisplayPriceNum());
            product.setShowPriceRange(priceInfo.isShowRange());

            boolean isOwner = currentUserId != null &&
                    currentUserId.equals(product.getCreateUserId());
            boolean remarkVisible = isFieldVisible(product.getRemarkType(), product.getRemarkUsers(), currentUserId, isOwner, context);
            product.setRemarkVisible(remarkVisible);
            if (!remarkVisible) product.setRemark(null);
            if (!isOwner) {
                product.setPrice(priceInfo.getDisplayPrice());
                product.setPriceNum(priceInfo.getDisplayPriceNum());
                if (priceInfo.getDisplayPrice() == null) {
                    product.setSpecDetailList(maskSpecDetailListPrices(product.getSpecDetailList()));
                }
            }
        }
    }

    public PriceDisplayInfo calculateDisplayPriceForList(Product product, Long currentUserId) {
        return calculateDisplayPriceForList(product, currentUserId, new PriceContext(currentUserId, customerTagMemberMapper));
    }

    /** 详情中的各档原价与显示价分开返回，避免把批发/打包价写成售价。 */
    public void calculateDetailPrices(Product product, Long currentUserId) {
        if (product == null) return;
        calculateDetailPrices(Collections.singletonList(product), currentUserId);
    }

    /**
     * 批量详情价计算：同一用户的标签只查询一次，避免商品列表逐条创建 PriceContext 产生 N+1 查询。
     */
    public void calculateDetailPrices(List<Product> products, Long currentUserId) {
        if (products == null || products.isEmpty()) return;
        PriceContext context = new PriceContext(currentUserId, customerTagMemberMapper);
        for (Product product : products) {
            if (product == null) continue;
            PriceDisplayInfo info = calculateDisplayPriceForList(product, currentUserId, context);
            product.setDisplayPrice(info.getDisplayPrice());
            product.setDisplayPriceLabel(info.getDisplayLabel());
            product.setDisplayPriceNum(info.getDisplayPriceNum());
            product.setShowPriceRange(info.isShowRange());
            applyDetailVisibility(product, currentUserId, context);
        }
    }

    /**
     * 普通订单复用显示价选档；规格缺该档价格时沿用商品显示价，不切换价格档。
     * 买家能看到价格时按买家档计价；买家看不到时与购买弹窗一致，回退到店主可售价。
     */
    public BigDecimal resolvePurchasePrice(Product product, Long currentUserId, String productSpec) {
        PriceDisplayInfo info = calculateDisplayPriceForList(product, currentUserId);
        if (info.getDisplayPrice() == null) {
            info = resolvePurchaseDisplayPrice(product);
        }
        if (info.getDisplayPrice() == null) {
            throw new BusinessException(400, "价格不可见，请联系卖家");
        }
        String priceKey = CartPriceUtils.getActivePriceKey(info.getDisplayLabel());
        String rawSpecs = product.getSpecDetailList();
        if (rawSpecs != null && !rawSpecs.trim().isEmpty()) {
            JSONArray specs;
            try {
                specs = JSONUtil.parseArray(rawSpecs);
            } catch (Exception e) {
                throw new BusinessException(400, "商品规格数据无效，请联系店主");
            }
            List<JSONObject> selectable = new ArrayList<>();
            for (int i = 0; i < specs.size(); i++) {
                JSONObject row = specs.getJSONObject(i);
                if (row != null && (!row.getStr("specValue", "").trim().isEmpty()
                        || !row.getStr("subSpecValue", "").trim().isEmpty())) selectable.add(row);
            }
            if (!selectable.isEmpty()) {
                String wanted = normalizePurchaseSpec(productSpec);
                if (wanted.isEmpty()) throw new BusinessException(400, "请选择商品规格");
                JSONObject selected = null;
                for (JSONObject row : selectable) {
                    String key = normalizePurchaseSpec(row.getStr("specValue", "") + " / " + row.getStr("subSpecValue", ""));
                    if (!wanted.equals(key)) continue;
                    if (selected != null) throw new BusinessException(400, "商品规格重复，请联系店主");
                    selected = row;
                }
                if (selected == null) throw new BusinessException(400, "商品规格不存在，请重新选择");
                BigDecimal specPrice = tryParseDecimal(selected.getStr(priceKey));
                if (specPrice != null && specPrice.signum() > 0) return specPrice;
            }
        }
        BigDecimal value = info.getDisplayPriceNum();
        if (value == null) value = tryParseDecimal(info.getDisplayPrice());
        return requirePurchasePrice(value);
    }

    private String normalizePurchaseSpec(String spec) {
        if (spec == null) return "";
        List<String> values = new ArrayList<>();
        for (String part : spec.split("[|/]")) {
            String value = part.trim();
            int separator = value.indexOf(':');
            if (separator >= 0) value = value.substring(separator + 1).trim();
            if (!value.isEmpty()) values.add(value);
        }
        Collections.sort(values);
        return String.join(" / ", values);
    }

    private BigDecimal requirePurchasePrice(BigDecimal value) {
        if (value == null || value.signum() <= 0) {
            throw new BusinessException(400, "所选商品或规格暂无可购买价格，请联系卖家");
        }
        return value;
    }

    public PriceDisplayInfo calculateDisplayPriceForList(Product product, Long currentUserId, PriceContext context) {
        boolean isOwner = currentUserId != null &&
                currentUserId.equals(product.getCreateUserId());

        List<PriceCandidate> candidates = new ArrayList<>();

        addPriceCandidate(candidates, "售价", product.getPrice(), product.getPriceNum(),
                product.getPriceType(), product.getPriceUsers(), currentUserId, isOwner, product.getPriceRangeType(), context);

        addPriceCandidate(candidates, "批发价", product.getPrice2(), product.getPrice2Num(),
                product.getPrice2Type(), product.getPrice2Users(), currentUserId, isOwner, product.getPriceRangeType(), context);

        addPriceCandidate(candidates, "打包价", product.getPrice3(), product.getPrice3Num(),
                product.getPrice3Type(), product.getPrice3Users(), currentUserId, isOwner, product.getPriceRangeType(), context);

        addPriceCandidate(candidates, "代发价", product.getPrice4(), product.getPrice4Num(),
                product.getPrice4Type(), product.getPrice4Users(), currentUserId, isOwner, product.getPriceRangeType(), context);

        addPriceCandidate(candidates, "拿货价", product.getPrice1(), product.getPrice1Num(),
                product.getPrice1Type(), product.getPrice1Users(), currentUserId, isOwner, product.getPriceRangeType(), context);

        if (candidates.isEmpty()) {
            return new PriceDisplayInfo(null, "价格私密", null, false);
        }

        // 优化点：公开价格和部分可见价格一起参与竞争，选择最低价或按规则选择
        String priceRule = product.getPriceRule();
        if (priceRule == null) {
            priceRule = "display_lowest";
        }

        PriceCandidate selected = selectPriceByRule(candidates, priceRule);

        if (selected == null) {
            return new PriceDisplayInfo(null, "暂无价格", null, false);
        }

        boolean showRange = selected.isRangePrice() && "display_range".equals(priceRule);
        String displayPrice = showRange ? selected.getPriceStr() : selected.getDisplayValue();

        return new PriceDisplayInfo(
                displayPrice,
                selected.getLabel(),
                selected.getPriceNum(),
                showRange
        );
    }

    /**
     * 详情页购买/购物车是否展示。风格1、风格2的访客与店主共用店主视角：
     * 按商品发布者能看到的售价判断，有大于 0 的价格就展示，不因访客看不到价格而改成询价。
     */
    public boolean hasPurchaseActions(Product product, Long currentUserId) {
        return isPositiveDisplayPrice(resolvePurchaseDisplayPrice(product));
    }

    /**
     * 购买弹窗用价：始终按店主视角取可售价。
     * 访客列表可见价被抹掉时，详情仍要能给出购买展示价，避免前端只显示「联系卖家」。
     */
    public PriceDisplayInfo resolvePurchaseDisplayPrice(Product product) {
        if (product == null) {
            return new PriceDisplayInfo(null, "暂无价格", null, false);
        }
        Long ownerId = product.getCreateUserId();
        return calculateDisplayPrice(product, ownerId);
    }

    /**
     * 访客详情抹价后若仍允许购买，把店主展示价回填到 displayPrice / price，供购买弹窗使用。
     */
    public void fillPurchaseDisplayPrice(Product product, PriceDisplayInfo purchasePrice) {
        if (product == null || !isPositiveDisplayPrice(purchasePrice)) {
            return;
        }
        if (isPositiveDisplayPrice(new PriceDisplayInfo(
                product.getDisplayPrice(),
                product.getDisplayPriceLabel(),
                product.getDisplayPriceNum(),
                Boolean.TRUE.equals(product.getShowPriceRange())))) {
            return;
        }
        product.setDisplayPrice(purchasePrice.getDisplayPrice());
        product.setDisplayPriceLabel(purchasePrice.getDisplayLabel());
        product.setDisplayPriceNum(purchasePrice.getDisplayPriceNum());
        product.setShowPriceRange(purchasePrice.isShowRange());
        product.setPrice(purchasePrice.getDisplayPrice());
        product.setPriceNum(purchasePrice.getDisplayPriceNum());
        product.setPriceVisible(true);
    }

    /**
     * 把访客可见售价收成一条公开价。范围价保留原文字，不再写成 null。
     */
    public ProductRequest.PriceInfo toVisitorPrice(Product product, Long currentUserId) {
        PriceDisplayInfo info = product == null
                ? new PriceDisplayInfo(null, "价格私密", null, false)
                : calculateDisplayPrice(product, currentUserId);
        if (!isPositiveDisplayPrice(info)) {
            return null;
        }
        ProductRequest.PriceInfo visible = new ProductRequest.PriceInfo();
        visible.setPrice(info.getDisplayPrice());
        visible.setType(1);
        visible.setIsRange(info.isShowRange());
        return visible;
    }

    private boolean isPositiveDisplayPrice(PriceDisplayInfo info) {
        if (info == null || info.getDisplayPrice() == null) {
            return false;
        }
        String raw = info.getDisplayPrice().trim();
        if (raw.isEmpty()) {
            return false;
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("[0-9]+(\\.[0-9]+)?").matcher(raw);
        boolean found = false;
        while (matcher.find()) {
            found = true;
            try {
                if (new BigDecimal(matcher.group()).compareTo(BigDecimal.ZERO) > 0) {
                    return true;
                }
            } catch (Exception ignored) {
                return true;
            }
        }
        return !found;
    }

    /**
     * 计算单个商品的显示价格
     */
    public PriceDisplayInfo calculateDisplayPrice(Product product, Long currentUserId) {
        boolean isOwner = currentUserId != null &&
                currentUserId.equals(product.getCreateUserId());

        List<PriceCandidate> candidates = new ArrayList<>();

        // 1. 获取所有可用的价格
        PriceContext context = new PriceContext(currentUserId, customerTagMemberMapper);
        addPriceCandidate(candidates, "售价", product.getPrice(), product.getPriceNum(),
                product.getPriceType(), product.getPriceUsers(), currentUserId, isOwner, product.getPriceRangeType(), context);

        addPriceCandidate(candidates, "拿货价", product.getPrice1(), product.getPrice1Num(),
                product.getPrice1Type(), product.getPrice1Users(), currentUserId, isOwner, product.getPriceRangeType(), context);

        addPriceCandidate(candidates, "批发价", product.getPrice2(), product.getPrice2Num(),
                product.getPrice2Type(), product.getPrice2Users(), currentUserId, isOwner, product.getPriceRangeType(), context);

        addPriceCandidate(candidates, "打包价", product.getPrice3(), product.getPrice3Num(),
                product.getPrice3Type(), product.getPrice3Users(), currentUserId, isOwner, product.getPriceRangeType(), context);

        addPriceCandidate(candidates, "代发价", product.getPrice4(), product.getPrice4Num(),
                product.getPrice4Type(), product.getPrice4Users(), currentUserId, isOwner, product.getPriceRangeType(), context);

        // 如果没有可见价格
        if (candidates.isEmpty()) {
            return new PriceDisplayInfo(null, "价格私密", null, false);
        }

        // 根据价格规则选择合适的显示价格
        String priceRule = product.getPriceRule();
        if (priceRule == null) {
            priceRule = "display_lowest";
        }

        PriceCandidate selected = selectPriceByRule(candidates, priceRule);

        if (selected == null) {
            return new PriceDisplayInfo(null, "暂无价格", null, false);
        }

        // 处理范围价格显示
        boolean showRange = selected.isRangePrice() && "display_range".equals(priceRule);

        String displayPrice = showRange ? selected.getPriceStr() : selected.getDisplayValue();

        return new PriceDisplayInfo(
                displayPrice,
                selected.getLabel(),
                selected.getPriceNum(),
                showRange
        );
    }

    /**
     * 添加价格候选
     */
    private void addPriceCandidate(List<PriceCandidate> candidates, String label,
                                   String priceStr, BigDecimal priceNum, Integer priceType,
                                   String priceUsersJson, Long currentUserId, boolean isOwner,
                                   String rangeType, PriceContext context) {

        if (!isPriceVisible(priceStr, priceNum, priceType, priceUsersJson, currentUserId, isOwner, context)) {
            return;
        }

        PriceCandidate candidate = new PriceCandidate();
        candidate.setLabel(label);
        candidate.setPriceStr(priceStr);
        candidate.setPriceNum(priceNum);
        candidate.setPriority(getPricePriority(label));
        candidate.setPriceType(normalizePriceType(priceType));

        // 性能优化：合并范围解析逻辑
        boolean isRange = isRangePrice(priceStr, rangeType);
        if (isRange) {
            PriceRange range = parsePriceRange(priceStr, context);
            if (range != null) {
                candidate.setRangePrice(true);
                candidate.setDisplayValue(range.getMinPrice().toPlainString());
                candidate.setMinPrice(range.getMinPrice());
                candidate.setMaxPrice(range.getMaxPrice());
            } else {
                isRange = false;
            }
        }
        if (!isRange) {
            candidate.setRangePrice(false);
            candidate.setDisplayValue(priceNum != null ? priceNum.toPlainString() : priceStr);
            candidate.setMinPrice(priceNum);
            candidate.setMaxPrice(priceNum);
        }

        candidates.add(candidate);
    }

    private int normalizePriceType(Integer priceType) {
        return priceType == null ? 1 : priceType;
    }

    /**
     * 根据规则选择价格
     */
    private PriceCandidate selectPriceByRule(List<PriceCandidate> candidates, String rule) {
        if (candidates.isEmpty()) {
            return null;
        }

        switch (rule) {
            case "display_lowest":
                // 显示最低价（按数值排序）
                return candidates.stream()
                        .filter(c -> c.getMinPrice() != null)
                        .min(Comparator.comparing(PriceCandidate::getMinPrice))
                        .orElse(candidates.get(0));

            case "display_range":
                // 显示范围（优先显示有范围的价格）
                return candidates.stream()
                        .filter(PriceCandidate::isRangePrice)
                        .findFirst()
                        .orElse(candidates.get(0));

            case "calculate_dynamic":
                // 动态计算（根据用户等级等，这里简化为显示批发价）
                return candidates.stream()
                        .filter(c -> "批发价".equals(c.getLabel()))
                        .findFirst()
                        .orElse(candidates.get(0));

            default:
                return candidates.get(0);
        }
    }

    /**
     * 判断价格是否可见
     */
    private boolean isPriceVisible(String priceStr, BigDecimal priceNum, Integer priceType,
                                   String priceUsersJson, Long currentUserId, boolean isOwner, PriceContext context) {

        // 价格为空或为零不可见
        String normalizedPriceStr = priceStr == null ? null : priceStr.trim();
        if ((normalizedPriceStr == null || normalizedPriceStr.isEmpty()) &&
                (priceNum == null || priceNum.compareTo(BigDecimal.ZERO) == 0)) {
            return false;
        }

        if (priceNum != null && priceNum.compareTo(BigDecimal.ZERO) == 0) {
            return false;
        }
        if (priceNum == null && normalizedPriceStr != null && !normalizedPriceStr.isEmpty()) {
            BigDecimal parsed = tryParseDecimal(normalizedPriceStr);
            if (parsed != null && parsed.compareTo(BigDecimal.ZERO) == 0) {
                return false;
            }
            if (isRangePrice(normalizedPriceStr, null)) {
                PriceRange range = parsePriceRange(normalizedPriceStr, context);
                if (range != null
                        && range.getMinPrice().compareTo(BigDecimal.ZERO) == 0
                        && range.getMaxPrice().compareTo(BigDecimal.ZERO) == 0) {
                    return false;
                }
            }
        }

        if (isOwner) {
            return true;
        }

        return isFieldVisible(priceType, priceUsersJson, currentUserId, isOwner, context);
    }

    private boolean isFieldVisible(Integer priceType, String priceUsersJson,
                                   Long currentUserId, boolean isOwner, PriceContext context) {
        if (isOwner) return true;
        int effectiveType = normalizePriceType(priceType);

        switch (effectiveType) {
            case 1: // 公开
                return true;
            case 2: // 私密
                return false;
            case 3: // 部分可见
                if (priceUsersJson == null || priceUsersJson.isEmpty()) return false;
                if (currentUserId == null) return false;
                try {
                    // 性能优化：JSON解析结果缓存
                    List<Long> tagIds = context.getTagIds(priceUsersJson);
                    if (tagIds == null || tagIds.isEmpty()) return false;
                    
                    // 内存判断
                    Set<Long> userTagIds = context.getUserTagIds();
                    for (Long tagId : tagIds) {
                        if (userTagIds.contains(tagId)) {
                            return true;
                        }
                    }
                    return false;
                } catch (Exception e) {
                    return false;
                }
            case 4: // 不给谁看
                if (priceUsersJson == null || priceUsersJson.isEmpty()) return true;
                if (currentUserId == null) return true;
                try {
                    List<Long> tagIds = context.getTagIds(priceUsersJson);
                    if (tagIds == null || tagIds.isEmpty()) return true;

                    Set<Long> userTagIds = context.getUserTagIds();
                    for (Long tagId : tagIds) {
                        if (userTagIds.contains(tagId)) {
                            return false;
                        }
                    }
                    return true;
                } catch (Exception e) {
                    return true;
                }
            default:
                return false;
        }
    }

    /** 为商品详情返回各字段权限，并移除访客无权读取的值。列表查询不调用此方法。 */
    public void applyDetailVisibility(Product product, Long currentUserId) {
        if (product == null) return;
        applyDetailVisibility(product, currentUserId,
                new PriceContext(currentUserId, customerTagMemberMapper));
    }

    private void applyDetailVisibility(Product product, Long currentUserId, PriceContext context) {
        boolean isOwner = currentUserId != null && currentUserId.equals(product.getCreateUserId());
        product.setPriceVisible(isFieldVisible(product.getPriceType(), product.getPriceUsers(), currentUserId, isOwner, context));
        product.setPrice1Visible(isFieldVisible(product.getPrice1Type(), product.getPrice1Users(), currentUserId, isOwner, context));
        product.setPrice2Visible(isFieldVisible(product.getPrice2Type(), product.getPrice2Users(), currentUserId, isOwner, context));
        product.setPrice3Visible(isFieldVisible(product.getPrice3Type(), product.getPrice3Users(), currentUserId, isOwner, context));
        product.setPrice4Visible(isFieldVisible(product.getPrice4Type(), product.getPrice4Users(), currentUserId, isOwner, context));
        product.setRemarkVisible(isFieldVisible(product.getRemarkType(), product.getRemarkUsers(), currentUserId, isOwner, context));
        if (isOwner) return;
        if (!product.getPriceVisible()) { product.setPrice(null); product.setPriceNum(null); }
        if (!product.getPrice1Visible()) { product.setPrice1(null); product.setPrice1Num(null); }
        if (!product.getPrice2Visible()) { product.setPrice2(null); product.setPrice2Num(null); }
        if (!product.getPrice3Visible()) { product.setPrice3(null); product.setPrice3Num(null); }
        if (!product.getPrice4Visible()) { product.setPrice4(null); product.setPrice4Num(null); }
        if (!product.getRemarkVisible()) product.setRemark(null);

        String specs = product.getSpecDetailList();
        if (specs == null || specs.trim().isEmpty()) return;
        try {
            JSONArray arr = JSONUtil.parseArray(specs);
            for (int i = 0; i < arr.size(); i++) {
                JSONObject spec = arr.getJSONObject(i);
                if (spec == null) continue;
                if (!product.getPriceVisible()) spec.remove("price");
                if (!product.getPrice1Visible()) spec.remove("price1");
                if (!product.getPrice2Visible()) spec.remove("price2");
                if (!product.getPrice3Visible()) spec.remove("price3");
                if (!product.getPrice4Visible()) spec.remove("price4");
            }
            product.setSpecDetailList(JSONUtil.toJsonStr(arr));
        } catch (Exception e) {
            // 无法识别的规格数据不能原样携带受限价格返回。
            product.setSpecDetailList(null);
        }
    }

    /**
     * 判断是否为范围价格
     */
    private boolean isRangePrice(String priceStr, String rangeType) {
        if (priceStr == null) return false;

        // 如果有明确的类型标记
        if ("range".equals(rangeType)) {
            return true;
        }

        // 使用正则严谨判断范围格式
        return RANGE_PATTERN.matcher(priceStr.trim()).matches();
    }

    /**
     * 解析价格范围
     */
    private PriceRange parsePriceRange(String priceStr, PriceContext context) {
        if (priceStr == null) {
            return null;
        }

        return context.getRange(priceStr, k -> {
            try {
                // 处理各种范围格式
                String[] parts = k.split("[~\\-至]");
                if (parts.length >= 2) {
                    BigDecimal min = new BigDecimal(parts[0].trim());
                    BigDecimal max = new BigDecimal(parts[1].trim());
                    return new PriceRange(min, max);
                } else {
                    BigDecimal single = new BigDecimal(k.trim());
                    return new PriceRange(single, single);
                }
            } catch (Exception e) {
                log.warn("解析价格范围失败: {}", k);
                return null;
            }
        });
    }

    private BigDecimal tryParseDecimal(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        if (normalized.isEmpty()) {
            return null;
        }
        if (!normalized.matches("^[+-]?\\d+(\\.\\d+)?$")) {
            return null;
        }
        try {
            return new BigDecimal(normalized);
        } catch (Exception e) {
            return null;
        }
    }

    private String maskSpecDetailListPrices(String specDetailListJson) {
        if (specDetailListJson == null || specDetailListJson.trim().isEmpty()) {
            return specDetailListJson;
        }
        try {
            JSONArray arr = JSONUtil.parseArray(specDetailListJson);
            for (int i = 0; i < arr.size(); i++) {
                Object item = arr.get(i);
                if (item instanceof JSONObject) {
                    JSONObject obj = (JSONObject) item;
                    obj.remove("price");
                    obj.remove("price1");
                    obj.remove("price2");
                    obj.remove("price3");
                    obj.remove("price4");
                }
            }
            return JSONUtil.toJsonStr(arr);
        } catch (Exception e) {
            return specDetailListJson;
        }
    }

    /**
     * 获取价格优先级
     */
    private int getPricePriority(String label) {
        switch (label) {
            case "售价": return 1;
            case "批发价": return 2;
            case "打包价": return 3;
            case "代发价": return 4;
            case "拿货价": return 5;
            default: return 6;
        }
    }

    @Data
    public static class PriceContext {
        private final Set<Long> userTagIds = new HashSet<>();
        private final Map<String, List<Long>> tagJsonCache = new HashMap<>();
        private final Map<String, PriceRange> rangeCache = new HashMap<>();

        public PriceContext(Long userId, CustomerTagMemberMapper mapper) {
            if (userId != null) {
                List<Long> tags = mapper.selectTagIdsByCustomerId(userId);
                if (tags != null) {
                    userTagIds.addAll(tags);
                }
            }
        }

        public List<Long> getTagIds(String json) {
            if (json == null) return Collections.emptyList();
            return tagJsonCache.computeIfAbsent(json, k -> {
                try {
                    return JSONUtil.toList(k, Long.class);
                } catch (Exception e) {
                    return Collections.emptyList();
                }
            });
        }

        public PriceRange getRange(String priceStr, java.util.function.Function<String, PriceRange> loader) {
            return rangeCache.computeIfAbsent(priceStr, loader);
        }
    }

    @Data
    @AllArgsConstructor
    public static class PriceRange {
        private BigDecimal minPrice;
        private BigDecimal maxPrice;
    }

    @Data
    private static class PriceCandidate {
        private String label;
        private String priceStr;
        private BigDecimal priceNum;
        private String displayValue;
        private BigDecimal minPrice;
        private BigDecimal maxPrice;
        private int priority;
        private int priceType;
        private boolean rangePrice;
    }

    @Data
    @AllArgsConstructor
    public static class PriceDisplayInfo {
        private String displayPrice;
        private String displayLabel;
        private BigDecimal displayPriceNum;
        private boolean showRange;
    }
}
