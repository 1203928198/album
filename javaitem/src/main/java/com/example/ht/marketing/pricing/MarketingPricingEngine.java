package com.example.ht.marketing.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/** Pure pricing rules; all prices and eligibility must be resolved by the server. */
public final class MarketingPricingEngine {
    private static final BigDecimal ZERO = new BigDecimal("0.00");
    public enum Kind { AMOUNT_REDUCTION, AMOUNT_DISCOUNT, COUNT_REDUCTION, COUNT_DISCOUNT, NTH_HALF, PICK_N }
    public enum CouponKind { REDUCTION, THRESHOLD_REDUCTION, DISCOUNT, FREE_SHIPPING }
    public enum Threshold { NONE, AMOUNT, COUNT }

    public static final class Line {
        public final long productId;
        public final BigDecimal unitPrice;
        public final int quantity;
        public final boolean seckill;
        public Line(long productId, BigDecimal unitPrice, int quantity, boolean seckill) {
            if (productId <= 0 || quantity <= 0) throw new IllegalArgumentException("商品和数量必须有效");
            this.productId = productId;
            this.unitPrice = monetary(unitPrice);
            this.quantity = quantity;
            this.seckill = seckill;
        }
    }
    public static final class Tier {
        public final BigDecimal threshold, benefit;
        public Tier(BigDecimal threshold, BigDecimal benefit) {
            this.threshold = nonnegative(threshold);
            this.benefit = nonnegative(benefit);
        }
    }
    public static final class Promotion {
        public final Kind kind;
        public final List<Tier> tiers;
        public final Set<Long> productIds;
        public final boolean mixProducts, stackable;
        public Promotion(Kind kind, List<Tier> tiers, Set<Long> productIds, boolean mixProducts, boolean stackable) {
            this.kind = Objects.requireNonNull(kind);
            if (tiers == null || tiers.isEmpty() || (kind == Kind.NTH_HALF && tiers.size() != 1))
                throw new IllegalArgumentException("活动档数无效");
            Set<BigDecimal> thresholds = new HashSet<>();
            for (Tier tier : tiers) {
                Objects.requireNonNull(tier);
                if (!thresholds.add(tier.threshold.stripTrailingZeros())) throw new IllegalArgumentException("活动门槛不能重复");
                if (countKind(kind)) {
                    if (tier.threshold.signum() <= 0) throw new IllegalArgumentException("件数必须为正整数");
                    tier.threshold.longValueExact();
                }
                if (kind == Kind.AMOUNT_DISCOUNT || kind == Kind.COUNT_DISCOUNT) rate(tier.benefit);
            }
            this.tiers = Collections.unmodifiableList(new ArrayList<>(tiers));
            this.productIds = scope(productIds);
            this.mixProducts = mixProducts;
            this.stackable = stackable;
        }
    }
    public static final class Coupon {
        public final CouponKind kind;
        public final Threshold thresholdKind;
        public final BigDecimal threshold, benefit;
        public final Set<Long> productIds;
        public Coupon(CouponKind kind, Threshold thresholdKind, BigDecimal threshold, BigDecimal benefit, Set<Long> productIds) {
            this.kind = Objects.requireNonNull(kind);
            this.thresholdKind = Objects.requireNonNull(thresholdKind);
            this.threshold = nonnegative(threshold);
            this.benefit = nonnegative(benefit);
            if (kind == CouponKind.DISCOUNT) rate(benefit);
            if (thresholdKind == Threshold.COUNT) threshold.longValueExact();
            this.productIds = scope(productIds);
        }
    }
    public static final class Quote {
        public final BigDecimal goodsTotal, promotionDiscount, couponDiscount, shippingFee, total;
        public final List<BigDecimal> lineAmounts;
        public final String couponUnavailableReason;
        private Quote(BigDecimal goodsTotal, BigDecimal promotionDiscount, BigDecimal couponDiscount,
                      BigDecimal shippingFee, List<BigDecimal> lineAmounts, String reason) {
            this.goodsTotal = goodsTotal;
            this.promotionDiscount = promotionDiscount;
            this.couponDiscount = couponDiscount;
            this.shippingFee = shippingFee;
            this.total = goodsTotal.add(shippingFee).subtract(promotionDiscount).subtract(couponDiscount);
            this.lineAmounts = Collections.unmodifiableList(new ArrayList<>(lineAmounts));
            this.couponUnavailableReason = reason;
        }
    }

    public Quote quote(List<Line> lines, Promotion promotion, Coupon coupon, BigDecimal shippingFee) {
        Objects.requireNonNull(lines);
        shippingFee = monetary(shippingFee);
        List<BigDecimal> amounts = new ArrayList<>();
        BigDecimal goods = ZERO;
        for (Line line : lines) {
            BigDecimal amount = line.unitPrice.multiply(BigDecimal.valueOf(line.quantity));
            amounts.add(amount);
            goods = goods.add(amount);
        }
        BigDecimal promotionDiscount = ZERO;
        if (promotion != null) {
            List<Integer> eligible = eligible(lines, promotion.productIds);
            List<List<Integer>> groups = new ArrayList<>();
            if (promotion.mixProducts) groups.add(eligible);
            else {
                Map<Long,List<Integer>> byProduct = new LinkedHashMap<>();
                for (int i : eligible) byProduct.computeIfAbsent(lines.get(i).productId, k -> new ArrayList<>()).add(i);
                groups.addAll(byProduct.values());
            }
            List<Integer> selected = Collections.emptyList();
            for (List<Integer> group : groups) {
                BigDecimal discount = promotionDiscount(lines, amounts, group, promotion);
                if (discount.compareTo(promotionDiscount) > 0) {
                    promotionDiscount = discount;
                    selected = group;
                }
            }
            allocate(amounts, selected, promotionDiscount);
        }
        BigDecimal couponDiscount = ZERO;
        String reason = null;
        if (coupon != null) {
            List<Integer> eligible = eligible(lines, coupon.productIds);
            BigDecimal subtotal = sum(amounts, eligible);
            BigDecimal thresholdValue = coupon.thresholdKind == Threshold.COUNT
                ? BigDecimal.valueOf(count(lines, eligible)) : subtotal;
            if (eligible.isEmpty()) reason = "没有适用的普通商品";
            else if (promotion != null && promotionDiscount.signum() > 0 && !promotion.stackable)
                reason = "所选活动不允许与优惠券叠加";
            else if (coupon.kind != CouponKind.REDUCTION && coupon.thresholdKind != Threshold.NONE
                    && thresholdValue.compareTo(coupon.threshold) < 0) reason = "未达到优惠券使用门槛";
            else {
                switch (coupon.kind) {
                    case FREE_SHIPPING: couponDiscount = shippingFee; break;
                    case DISCOUNT: couponDiscount = subtotal.multiply(BigDecimal.ONE.subtract(coupon.benefit))
                            .setScale(2,RoundingMode.HALF_UP); break;
                    default: couponDiscount = monetary(coupon.benefit).min(subtotal);
                }
                if (coupon.kind != CouponKind.FREE_SHIPPING) allocate(amounts, eligible, couponDiscount);
            }
        }
        return new Quote(goods,promotionDiscount,couponDiscount,shippingFee,amounts,reason);
    }

    private static BigDecimal promotionDiscount(List<Line> lines, List<BigDecimal> amounts,
                                                List<Integer> eligible, Promotion promotion) {
        BigDecimal subtotal = sum(amounts,eligible);
        long quantity = count(lines,eligible);
        BigDecimal measured = countKind(promotion.kind) ? BigDecimal.valueOf(quantity) : subtotal;
        Tier selected = null;
        for (Tier tier : promotion.tiers) {
            if (measured.compareTo(tier.threshold) >= 0 && (selected == null || tier.threshold.compareTo(selected.threshold) > 0))
                selected = tier;
        }
        if (selected == null || eligible.isEmpty()) return ZERO;
        BigDecimal discount;
        switch (promotion.kind) {
            case AMOUNT_DISCOUNT: case COUNT_DISCOUNT:
                discount = subtotal.multiply(BigDecimal.ONE.subtract(selected.benefit)); break;
            case NTH_HALF:
                discount = rankedUnitPrice(lines,eligible,selected.threshold.longValueExact()).multiply(new BigDecimal("0.5")); break;
            case PICK_N:
                discount = highestUnitsTotal(lines,eligible,selected.threshold.longValueExact()).subtract(selected.benefit); break;
            default: discount = selected.benefit;
        }
        return discount.max(ZERO).min(subtotal).setScale(2,RoundingMode.HALF_UP);
    }
    private static boolean countKind(Kind kind) {
        return kind == Kind.COUNT_REDUCTION || kind == Kind.COUNT_DISCOUNT || kind == Kind.NTH_HALF || kind == Kind.PICK_N;
    }
    private static List<Integer> eligible(List<Line> lines, Set<Long> scope) {
        List<Integer> result = new ArrayList<>();
        for (int i=0;i<lines.size();i++) {
            Line line = lines.get(i);
            if (!line.seckill && (scope == null || scope.contains(line.productId))) result.add(i);
        }
        return result;
    }
    private static long count(List<Line> lines, List<Integer> indices) {
        long result=0;
        for (int index : indices) result=Math.addExact(result,lines.get(index).quantity);
        return result;
    }
    private static BigDecimal sum(List<BigDecimal> amounts, List<Integer> indices) {
        BigDecimal result=ZERO;
        for (int i : indices) result=result.add(amounts.get(i));
        return result;
    }
    private static List<Integer> ranked(List<Line> lines, List<Integer> indices) {
        List<Integer> result=new ArrayList<>(indices);
        result.sort((a,b) -> lines.get(b).unitPrice.compareTo(lines.get(a).unitPrice));
        return result;
    }
    private static BigDecimal rankedUnitPrice(List<Line> lines, List<Integer> indices, long rank) {
        for (int i : ranked(lines,indices)) {
            if (rank <= lines.get(i).quantity) return lines.get(i).unitPrice;
            rank-=lines.get(i).quantity;
        }
        throw new IllegalArgumentException("活动件数不足");
    }
    private static BigDecimal highestUnitsTotal(List<Line> lines,List<Integer> indices,long quantity) {
        BigDecimal result=ZERO;
        for (int i : ranked(lines,indices)) {
            long used=Math.min(quantity,lines.get(i).quantity);
            result=result.add(lines.get(i).unitPrice.multiply(BigDecimal.valueOf(used)));
            quantity-=used;
            if (quantity==0) break;
        }
        return result;
    }
    /** Allocate in cents, then distribute remainder without creating a negative line. */
    private static void allocate(List<BigDecimal> amounts,List<Integer> indices,BigDecimal discount) {
        if (discount.signum()==0) return;
        BigDecimal subtotal=sum(amounts,indices), remaining=discount;
        for (int i : indices) {
            BigDecimal part=discount.multiply(amounts.get(i)).divide(subtotal,2,RoundingMode.DOWN);
            amounts.set(i,amounts.get(i).subtract(part));
            remaining=remaining.subtract(part);
        }
        for (int p=indices.size()-1;p>=0 && remaining.signum()>0;p--) {
            int i=indices.get(p);
            BigDecimal part=remaining.min(amounts.get(i));
            amounts.set(i,amounts.get(i).subtract(part));
            remaining=remaining.subtract(part);
        }
        if (remaining.signum()!=0) throw new IllegalStateException("优惠分摊金额不一致");
    }
    private static Set<Long> scope(Set<Long> ids) {
        return ids==null ? null : Collections.unmodifiableSet(new HashSet<>(ids));
    }
    private static BigDecimal nonnegative(BigDecimal n) {
        if (n==null || n.signum()<0) throw new IllegalArgumentException("金额或门槛不能为负");
        return n;
    }
    private static BigDecimal monetary(BigDecimal n) { return nonnegative(n).setScale(2,RoundingMode.UNNECESSARY); }
    private static void rate(BigDecimal n) {
        if (n.signum()<=0 || n.compareTo(BigDecimal.ONE)>0) throw new IllegalArgumentException("折扣比例必须大于0且不超过1");
    }
}
