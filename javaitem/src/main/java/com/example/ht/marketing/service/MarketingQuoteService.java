package com.example.ht.marketing.service;

import com.example.ht.dto.OrderCreateDTO;
import com.example.ht.marketing.dto.*;
import com.example.ht.marketing.entity.*;
import com.example.ht.marketing.mapper.*;
import com.example.ht.marketing.pricing.*;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.entity.Product;
import com.example.ht.exception.BusinessException;
import cn.hutool.json.JSONUtil;
import cn.hutool.crypto.digest.DigestUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service @RequiredArgsConstructor
public class MarketingQuoteService {
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.ht.product.service.ProductPriceService productPriceService;
    private final ProductMapper products;
    private final MarketingActivityMapper activities;
    private final MarketingUserCouponMapper coupons;
    private final MarketingSeckillUsageMapper usage;
    private final MarketingService marketing;
    private final MarketingProductPriceResolver prices;
    private final MarketingPricingEngine engine=new MarketingPricingEngine();

    public MarketingQuote quote(Long user,OrderCreateDTO request,BigDecimal shippingFee) { return quote(user,request,shippingFee,Collections.emptyMap()); }
    public MarketingQuote quoteForBinding(Long user,OrderCreateDTO request,BigDecimal shippingFee,Map<Long,MarketingActivity> locked) { return quote(user,request,shippingFee,locked); }
    private MarketingQuote quote(Long user,OrderCreateDTO request,BigDecimal shippingFee,Map<Long,MarketingActivity> locked) {
        require(user!=null,"请先登录");
        require(request!=null && request.getItems()!=null && !request.getItems().isEmpty(),"订单项不能为空");
        require(Integer.valueOf(1).equals(request.getOrderType()),"营销仅适用于商品订单");
        require(request.getItems().size()<=200,"单次商品行数不能超过200");
        MarketingQuote result=new MarketingQuote();
        List<Product> loaded=new ArrayList<>();
        Map<Long,Long> quantities=new HashMap<>(); Map<String,Long> specQuantities=new HashMap<>();
        for(OrderCreateDTO.OrderItemDTO item:request.getItems()) {
            require(item!=null && item.getProductId()!=null && item.getQuantity()!=null && item.getQuantity()>0,"商品数量无效");
            Product p=products.selectById(item.getProductId());
            require(p!=null && Integer.valueOf(1).equals(p.getStatus()),"商品不存在或已下架");
            if(result.getShopUserId()==null) result.setShopUserId(p.getCreateUserId());
            require(result.getShopUserId().equals(p.getCreateUserId()),"请分店铺分别下单");
            quantities.merge(p.getId(),item.getQuantity().longValue(),Math::addExact);
            // 使用数据库中的规格顺序，使数量合计与后续订单扣库存指向同一SKU。
            item.setProductSpec(prices.canonicalSpec(p,item.getProductSpec()));
            String key=specKey(p.getId(),item.getProductSpec());
            specQuantities.merge(key,item.getQuantity().longValue(),Math::addExact); loaded.add(p);
        }
        List<MarketingView> flashActivities=(locked.isEmpty()?marketing.shopActivities(user,result.getShopUserId()):marketing.shopActivities(user,result.getShopUserId(),locked)).stream()
            .filter(a -> "SECKILL".equals(a.getCategory())).collect(Collectors.toList());
        List<MarketingPricingEngine.Line> lines=new ArrayList<>();
        StringBuilder fingerprint=new StringBuilder().append(user).append('|').append(request.getAddressId()).append('|')
            .append(request.getDeliveryType()).append('|').append(request.getPickupPointId());
        Map<Long,MarketingView> flashById=new HashMap<>();
        Map<Long,MarketingView> flashByProduct=new HashMap<>();
        for(int i=0;i<loaded.size();i++) {
            Product p=loaded.get(i); OrderCreateDTO.OrderItemDTO item=request.getItems().get(i);
            require(p.getInventory()==null || p.getInventory()>=quantities.get(p.getId()),"商品库存不足");
            prices.requireStock(p,item.getProductSpec(),specQuantities.get(specKey(p.getId(),item.getProductSpec())));
            BigDecimal unit=prices.resolve(p,item.getProductSpec(),"PRICE"); MarketingView flash=null;
            for(MarketingView a:flashActivities) {
                if(!applicable(a,p.getId())) continue;
                MarketingView effective=marketing.effectiveSeckill(a,p.getId());
                if(effective==null)continue;
                BigDecimal flashPrice=seckillPrice(p,item.getProductSpec(),effective);
                if(flashPrice==null) continue;
                unit=flashPrice; flash=effective; break;
            }
            // 普通商品报价复用买家显示价，营销活动保留原价格基准与算法。
            if(flash==null && request.getPromotionId()==null && request.getUserCouponId()==null)
                unit=productPriceService.resolvePurchasePrice(p,user,item.getProductSpec());
            require(unit!=null,"商品没有可用售价");
            MarketingQuote.Item output=new MarketingQuote.Item(); output.setProductId(p.getId()); output.setProductSpec(item.getProductSpec());
            output.setQuantity(item.getQuantity()); output.setUnitPrice(unit);
            if(flash!=null) {
                output.setSeckillActivityId(flash.getId());output.setSeckillPerUserLimit(flash.getProductPerUserLimit());flashById.put(flash.getId(),flash);flashByProduct.put(p.getId(),flash);
                result.getSeckillQuantities().merge(flash.getId(),item.getQuantity().longValue(),Math::addExact);
                fingerprint.append('|').append(JSONUtil.toJsonStr(flash));
            }
            result.getItems().add(output); lines.add(new MarketingPricingEngine.Line(p.getId(),unit,item.getQuantity(),flash!=null));
            fingerprint.append('|').append(p.getId()).append(':').append(item.getProductSpec()).append(':').append(unit).append(':').append(item.getQuantity());
        }
        for(Map.Entry<Long,Long> e:result.getSeckillQuantities().entrySet()) {
            Integer limit=flashById.get(e.getKey()).getPerUserLimit();
            require(limit==null || usage.usedQuantity(e.getKey(),user)+e.getValue()<=limit,"已超过秒杀每人限购数量");
        }
        for(Map.Entry<Long,MarketingView> entry:flashByProduct.entrySet()) {
            MarketingView v=entry.getValue();Integer limit=v.getProductPerUserLimit();
            require(limit==null || usage.usedProductQuantity(v.getId(),entry.getKey(),user)+quantities.get(entry.getKey())<=limit,"已超过该商品每人限购数量");
        }
        MarketingPricingEngine.Promotion promotion=null;
        if(request.getPromotionId()!=null) {
            MarketingActivity row=activities.selectById(request.getPromotionId());
            require(row!=null && result.getShopUserId().equals(row.getShopUserId()) && "PROMOTION".equals(row.getCategory()),"所选活动不属于当前店铺");
            require(marketing.active(row) && marketing.canParticipate(user,row,null),"所选活动已失效或不适用于当前买家");
            MarketingView v=marketing.view(row);
            promotion=new MarketingPricingEngine.Promotion(MarketingPricingEngine.Kind.valueOf(v.getRuleType()),
                v.getRules().stream().map(r -> new MarketingPricingEngine.Tier(r.getThreshold(),r.getBenefit())).collect(Collectors.toList()),scope(v),v.getMixProducts(),v.getStackable());
            result.setPromotionId(row.getId()); fingerprint.append('|').append(JSONUtil.toJsonStr(v));
        }
        MarketingPricingEngine.Coupon coupon=null;
        if(request.getUserCouponId()!=null) {
            MarketingUserCoupon c=coupons.selectById(request.getUserCouponId());
            require(c!=null && user.equals(c.getUserId()) && result.getShopUserId().equals(c.getShopUserId()),"优惠券不属于当前买家或店铺");
            require("AVAILABLE".equals(c.getStatus()),"优惠券已使用");
            MarketingActivity template=activities.selectById(c.getActivityId());
            require(template!=null && marketing.active(template),"优惠券已失效");
            MarketingView v;
            try { v=JSONUtil.toBean(c.getDefinitionSnapshot(),MarketingView.class); }
            catch(RuntimeException e) { throw new BusinessException(400,"优惠券数据无效，请联系店主"); }
            LocalDateTime now=LocalDateTime.now();
            require(v.getStartsAt()!=null && v.getEndsAt()!=null && !now.isBefore(v.getStartsAt()) && now.isBefore(v.getEndsAt()),"优惠券已过期或未开始");
            MarketingDefinition.Rule r=v.getRules().get(0);
            MarketingPricingEngine.Threshold threshold="FREE_SHIPPING".equals(v.getRuleType())
                ? MarketingPricingEngine.Threshold.valueOf(v.getShippingThreshold()) : "REDUCTION".equals(v.getRuleType())
                ? MarketingPricingEngine.Threshold.NONE : MarketingPricingEngine.Threshold.AMOUNT;
            coupon=new MarketingPricingEngine.Coupon(MarketingPricingEngine.CouponKind.valueOf(v.getRuleType()),threshold,r.getThreshold(),r.getBenefit(),scope(v));
            result.setUserCouponId(c.getId()); result.setCouponRuleType(v.getRuleType()); fingerprint.append('|').append(c.getId()).append(':').append(c.getDefinitionSnapshot());
        }
        MarketingPricingEngine.Quote q=engine.quote(lines,promotion,coupon,shippingFee);
        result.setGoodsTotalAmount(q.goodsTotal); result.setShippingFee(q.shippingFee); result.setPromotionDiscount(q.promotionDiscount);
        result.setCouponDiscount(q.couponDiscount); result.setTotalAmount(q.total); result.setCouponUnavailableReason(q.couponUnavailableReason);
        for(int i=0;i<result.getItems().size();i++) result.getItems().get(i).setAmount(q.lineAmounts.get(i));
        fingerprint.append('|').append(JSONUtil.toJsonStr(result)); result.setQuoteToken(DigestUtil.sha256Hex(fingerprint.toString()));
        return result;
    }
    public BigDecimal seckillPrice(Product product,String spec,MarketingView activity) {
        activity=marketing.effectiveSeckill(activity,product.getId());
        if(activity==null)return null;
        if(activity.getIndependentProductId()!=null)return activity.getRules().get(0).getBenefit().setScale(2,RoundingMode.HALF_UP);
        BigDecimal base=prices.resolve(product,spec,activity.getPriceBasis());
        if(base==null || base.signum()<=0) return null;
        MarketingDefinition.Rule rule=activity.getRules().get(0);
        BigDecimal result;
        if("FIXED_PRICE".equals(activity.getRuleType())) result=rule.getBenefit();
        else if("PERCENT_OFF".equals(activity.getRuleType())) result=base.multiply(rule.getBenefit());
        else result=base.subtract(rule.getBenefit()).max(BigDecimal.ZERO);
        return result.setScale(2,RoundingMode.HALF_UP);
    }
    private String specKey(Long product,String spec) {
        return product+"|"+String.join(" / ",Arrays.stream(Objects.toString(spec,"").split("/",-1)).map(String::trim).toArray(String[]::new));
    }
    private Set<Long> scope(MarketingView v) { return "ALL".equals(v.getScope()) ? null : new HashSet<>(v.getProductIds()); }
    private boolean applicable(MarketingView v,Long product) { return "ALL".equals(v.getScope()) || v.getProductIds().contains(product); }
    private void require(boolean ok,String message) { if(!ok) throw new BusinessException(400,message); }
}
