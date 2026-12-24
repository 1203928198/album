package com.example.ht.marketing.service;

import com.example.ht.dto.OrderCreateDTO;
import com.example.ht.marketing.dto.MarketingQuote;
import com.example.ht.marketing.entity.*;
import com.example.ht.marketing.mapper.*;
import com.example.ht.exception.BusinessException;
import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;

@Service @RequiredArgsConstructor
public class MarketingOrderBindingService {
    private final MarketingActivityMapper activities;
    private final MarketingUserCouponMapper coupons;
    private final MarketingSeckillUsageMapper usage;
    private final MarketingOrderSnapshotMapper snapshots;
    private final MarketingQuoteService quotes;

    public MarketingQuote orderDetail(String orderNo,Long user) {
        require(user!=null,"未登录");
        MarketingOrderSnapshot row=snapshots.findByOrder(orderNo);
        if(row==null) return null;
        require(user.equals(row.getUserId()) || user.equals(row.getShopUserId()),"无权查看此订单优惠");
        return JSONUtil.toBean(row.getQuoteSnapshot(),MarketingQuote.class);
    }

    @Transactional(rollbackFor=Exception.class)
    public void bind(String orderNo,Long user,OrderCreateDTO request,MarketingQuote quoted) {
        require(orderNo!=null && !orderNo.isEmpty() && user!=null && request!=null && quoted!=null,"营销订单参数无效");
        MarketingOrderSnapshot existing=snapshots.findByOrder(orderNo);
        if(existing!=null) { requireSame(existing,user,quoted); return; }
        // Consistent activity lock order prevents edits/end/claims from racing order binding.
        SortedSet<Long> ids=new TreeSet<>(quoted.getSeckillQuantities().keySet());
        if(quoted.getPromotionId()!=null) ids.add(quoted.getPromotionId());
        if(quoted.getUserCouponId()!=null) {
            MarketingUserCoupon c=coupons.selectById(quoted.getUserCouponId());
            require(c!=null,"优惠券不存在"); ids.add(c.getActivityId());
        }
        Map<Long,MarketingActivity> locked=new HashMap<>();
        for(Long id:ids) locked.put(id,activities.lockById(id));
        // Locking read sees a concurrent committed binding even at REPEATABLE READ isolation.
        existing=snapshots.lockByOrder(orderNo);
        if(existing!=null) { requireSame(existing,user,quoted); return; }
        MarketingQuote fresh=quotes.quoteForBinding(user,request,quoted.getShippingFee(),locked);
        require(Objects.equals(fresh.getQuoteToken(),quoted.getQuoteToken()),"商品或优惠已变化，请重新确认订单");
        boolean selected=fresh.getPromotionId()!=null || fresh.getUserCouponId()!=null || !fresh.getSeckillQuantities().isEmpty();
        if(selected || request.getQuoteToken()!=null) require(Objects.equals(request.getQuoteToken(),fresh.getQuoteToken()),"订单信息已变化，请重新确认");
        require(fresh.getCouponUnavailableReason()==null,"所选优惠券不可用，请重新选择");
        for(Map.Entry<Long,Long> e:fresh.getSeckillQuantities().entrySet()) {
            MarketingActivity a=locked.get(e.getKey()); require(a!=null,"秒杀活动已变化，请重新确认");
            Integer limit=a.getPerUserLimit();
            if(limit!=null) {
                // Initial quoting may have established an older REPEATABLE READ snapshot.
                // A locking read must see quota consumed by the preceding committed order.
                Long used=usage.lockUsedQuantity(e.getKey(),user);
                require((used==null?0L:used)+e.getValue()<=limit,"已超过秒杀每人限购数量");
            }
        }
        Map<String,Long> productQuantities=new LinkedHashMap<>();
        Map<String,MarketingQuote.Item> productItems=new LinkedHashMap<>();
        for(MarketingQuote.Item item:fresh.getItems()) if(item.getSeckillActivityId()!=null) {
            String key=item.getSeckillActivityId()+"|"+item.getProductId();
            productQuantities.merge(key,item.getQuantity().longValue(),Math::addExact);productItems.put(key,item);
        }
        for(Map.Entry<String,Long> e:productQuantities.entrySet()) {
            MarketingQuote.Item item=productItems.get(e.getKey());
            if(item.getSeckillPerUserLimit()!=null){
                Long used=usage.lockUsedProductQuantity(item.getSeckillActivityId(),item.getProductId(),user);
                require((used==null?0L:used)+e.getValue()<=item.getSeckillPerUserLimit(),"已超过该商品每人限购数量");
            }
        }
        if(fresh.getUserCouponId()!=null) require(coupons.occupy(fresh.getUserCouponId(),user,orderNo)==1,"优惠券已使用");
        for(Map.Entry<Long,Long> e:fresh.getSeckillQuantities().entrySet()) usage.addQuantity(e.getKey(),user,e.getValue());
        for(Map.Entry<String,Long> e:productQuantities.entrySet()) {
            MarketingQuote.Item item=productItems.get(e.getKey());usage.addProductQuantity(item.getSeckillActivityId(),item.getProductId(),user,e.getValue());
        }
        MarketingOrderSnapshot row=new MarketingOrderSnapshot(); row.setOrderNo(orderNo); row.setUserId(user); row.setShopUserId(fresh.getShopUserId());
        row.setPromotionId(fresh.getPromotionId()); row.setUserCouponId(fresh.getUserCouponId()); row.setGoodsTotal(fresh.getGoodsTotalAmount());
        row.setShippingFee(fresh.getShippingFee()); row.setPromotionDiscount(fresh.getPromotionDiscount()); row.setCouponDiscount(fresh.getCouponDiscount());
        row.setPayableTotal(fresh.getTotalAmount()); row.setQuoteSnapshot(JSONUtil.toJsonStr(fresh)); row.setCreatedAt(LocalDateTime.now());
        snapshots.insert(row);
    }
    @Transactional(rollbackFor=Exception.class)
    public void onPaid(String orderNo) {
        MarketingOrderSnapshot row=snapshots.lockByOrder(orderNo);
        if(row==null || row.getPaidAt()!=null) return;
        if(row.getUserCouponId()!=null) require(coupons.redeem(row.getUserCouponId(),orderNo)==1,"订单优惠券核销状态异常");
        snapshots.markPaid(orderNo);
    }
    private void requireSame(MarketingOrderSnapshot row,Long user,MarketingQuote quote) {
        require(user.equals(row.getUserId()),"营销订单归属不匹配");
        MarketingQuote saved=JSONUtil.toBean(row.getQuoteSnapshot(),MarketingQuote.class);
        require(Objects.equals(saved.getQuoteToken(),quote.getQuoteToken()),"订单优惠信息不一致，请重新确认");
    }
    private void require(boolean ok,String message) { if(!ok) throw new BusinessException(400,message); }
}
