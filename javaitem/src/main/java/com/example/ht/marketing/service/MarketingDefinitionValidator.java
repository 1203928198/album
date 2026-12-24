package com.example.ht.marketing.service;

import com.example.ht.exception.BusinessException;
import com.example.ht.marketing.dto.MarketingDefinition;
import com.example.ht.marketing.dto.MarketingDefinition.Rule;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.util.*;

@Component
public class MarketingDefinitionValidator {
    private static final Set<String> PROMOTIONS = values("AMOUNT_REDUCTION","AMOUNT_DISCOUNT","COUNT_REDUCTION","COUNT_DISCOUNT","NTH_HALF","PICK_N");
    private static final Set<String> COUPONS = values("REDUCTION","THRESHOLD_REDUCTION","DISCOUNT","FREE_SHIPPING");
    private static final Set<String> SECKILLS = values("FIXED_PRICE","PERCENT_OFF","PRICE_REDUCTION");
    private static Set<String> values(String... v) { return new HashSet<>(Arrays.asList(v)); }

    public void validate(MarketingDefinition d) {
        require(d != null,"活动参数不能为空");
        boolean promo="PROMOTION".equals(d.getCategory()), coupon="COUPON".equals(d.getCategory()), flash="SECKILL".equals(d.getCategory());
        require(promo || coupon || flash,"活动类别无效");
        require((promo ? PROMOTIONS : coupon ? COUPONS : SECKILLS).contains(d.getRuleType()),"优惠类型无效");
        require(d.getTitle()!=null && !d.getTitle().trim().isEmpty() && d.getTitle().length()<=120,"活动标题不能为空且不超过120字");
        require(d.getStartsAt()!=null && d.getEndsAt()!=null && d.getEndsAt().isAfter(d.getStartsAt()),"结束时间必须晚于开始时间");
        require(values("ALL","PARTIAL").contains(d.getScope()),"商品范围无效");
        checkIds(d.getProductIds(),"商品"); checkIds(d.getTagIds(),"标签");
        if("PARTIAL".equals(d.getScope())) require(d.getProductIds()!=null && !d.getProductIds().isEmpty(),"请添加活动商品");
        require(values("ALL","PRIVATE","TAGS_INCLUDE","TAGS_EXCLUDE").contains(d.getAudience()),"参与人群无效");
        if(d.getAudience().startsWith("TAGS_")) require(d.getTagIds()!=null && !d.getTagIds().isEmpty(),"请选择客户标签");
        require(!"PRIVATE".equals(d.getAudience()) || coupon,"私密发券仅适用于优惠券");
        if(flash) {
            require(values("HIGHEST","PRICE","PRICE1","PRICE2","PRICE3","PRICE4").contains(d.getPriceBasis()),"价格基准无效");
            require(d.getPerUserLimit()==null || d.getPerUserLimit()>0,"每人限购必须为正整数或不限购");
        }
        if(coupon) {
            require(d.getIssueTotal()!=null && d.getIssueTotal()>0,"发券总量必须为正整数");
            require(d.getPerUserLimit()!=null && d.getPerUserLimit()>0,"每人限领必须为正整数");
            if("FREE_SHIPPING".equals(d.getRuleType())) require(values("NONE","AMOUNT","COUNT").contains(d.getShippingThreshold()),"包邮条件无效");
        }
        require(d.getInstructions()==null || d.getInstructions().length()<=256,"使用须知不能超过256字");
        require(d.getRules()!=null && !d.getRules().isEmpty(),"请添加优惠规则");
        require(d.getRules().size()<=100,"优惠规则不能超过100档");
        if(!promo || "NTH_HALF".equals(d.getRuleType())) require(d.getRules().size()==1,"该优惠类型仅支持一档");
        Set<BigDecimal> thresholds=new HashSet<>();
        for(Rule r : d.getRules()) {
            require(r!=null && r.getThreshold()!=null && r.getBenefit()!=null,"优惠规则不完整");
            require(r.getThreshold().signum()>=0 && r.getBenefit().signum()>=0,"门槛和优惠不能为负");
            require(thresholds.add(r.getThreshold().stripTrailingZeros()),"优惠门槛不能重复");
            boolean count=d.getRuleType().startsWith("COUNT_") || "NTH_HALF".equals(d.getRuleType()) || "PICK_N".equals(d.getRuleType())
                || (coupon && "FREE_SHIPPING".equals(d.getRuleType()) && "COUNT".equals(d.getShippingThreshold()));
            if(count) require(r.getThreshold().signum()>0 && integer(r.getThreshold()),"件数门槛必须为正整数");
            else require(decimal(r.getThreshold(),2),"金额门槛最多两位小数");
            boolean rate=d.getRuleType().endsWith("DISCOUNT") || "DISCOUNT".equals(d.getRuleType()) || "PERCENT_OFF".equals(d.getRuleType());
            if(rate) require(r.getBenefit().signum()>0 && r.getBenefit().compareTo(BigDecimal.ONE)<=0 && decimal(r.getBenefit(),4),"折扣比例必须大于0且不超过1，最多四位小数");
            else require(decimal(r.getBenefit(),2),"优惠金额最多两位小数");
            if("NTH_HALF".equals(d.getRuleType())) require(r.getBenefit().compareTo(new BigDecimal("0.5"))==0,"第N件优惠固定为半价");
        }
        require(d.getMixProducts()!=null && d.getStackable()!=null,"凑单和叠券设置不能为空");
    }
    private void checkIds(List<Long> ids,String label) {
        if(ids==null) return;
        require(ids.size()<=10000,label+"选择过多");
        Set<Long> seen=new HashSet<>();
        for(Long id:ids) require(id!=null && id>0 && seen.add(id),label+"标识无效或重复");
    }
    private boolean integer(BigDecimal n) {
        try { return n.longValueExact()<=Integer.MAX_VALUE; } catch(ArithmeticException e) { return false; }
    }
    private boolean decimal(BigDecimal n,int scale) { return n.stripTrailingZeros().scale()<=scale && n.precision()-n.scale()<=12; }
    private void require(boolean valid,String message) { if(!valid) throw new BusinessException(400,message); }
}
