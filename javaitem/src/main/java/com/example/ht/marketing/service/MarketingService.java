package com.example.ht.marketing.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.exception.BusinessException;
import com.example.ht.marketing.dto.*;
import com.example.ht.marketing.entity.*;
import com.example.ht.marketing.mapper.*;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.entity.Product;
import com.example.ht.customertag.mapper.*;
import com.example.ht.customertag.entity.CustomerTag;
import com.example.ht.user.service.UserFollowService;
import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service @RequiredArgsConstructor
public class MarketingService {
    private final MarketingActivityMapper activities;
    private final MarketingRuleMapper rules;
    private final MarketingProductMapper ranges;
    private final MarketingTagMapper tags;
    private final MarketingUserCouponMapper coupons;
    private final ProductMapper products;
    private final CustomerTagMapper customerTags;
    private final CustomerTagMemberMapper members;
    private final UserFollowService follows;
    private final MarketingDefinitionValidator validator;

    public List<MarketingView> list(Long owner,String category) {
        login(owner);
        QueryWrapper<MarketingActivity> query=new QueryWrapper<MarketingActivity>().eq("shop_user_id",owner).orderByDesc("id");
        if(category!=null) query.eq("category",category);
        return activities.selectList(query).stream().map(this::view).collect(Collectors.toList());
    }
    public MarketingView detail(Long owner,Long id) { login(owner); return view(owned(owner,activities.selectById(id))); }

    @Transactional(rollbackFor=Exception.class)
    public MarketingView save(Long owner,MarketingDefinition input) {
        login(owner); validator.validate(input);
        MarketingActivity existing=input.getId()==null ? null : owned(owner,activities.lockById(input.getId()));
        if(existing!=null) {
            require(!Boolean.TRUE.equals(existing.getEnded()),"已结束活动不能编辑");
            require(existing.getCategory().equals(input.getCategory()),"不能更换活动类别");
            if("PROMOTION".equals(existing.getCategory())) require(existing.getRuleType().equals(input.getRuleType()),"已创建的促销不能更换优惠方式");
            if("COUPON".equals(existing.getCategory())) require(input.getIssueTotal()>=existing.getIssuedCount(),"发券总量不能小于已领取数量");
        }
        if("PROMOTION".equals(input.getCategory()) && "NTH_HALF".equals(input.getRuleType())) {
            java.math.BigDecimal ordinal=input.getRules().get(0).getThreshold();
            if(existing==null) require(ordinal.compareTo(java.math.BigDecimal.valueOf(2))==0,"新建活动仅支持第2件半价");
            else {
                List<MarketingRule> originalRules=rules.findByActivity(existing.getId());
                require(originalRules.size()==1 && ordinal.compareTo(originalRules.get(0).getThreshold())==0,"已创建的半价活动不能更换件数");
            }
        }
        if("PARTIAL".equals(input.getScope())) for(Long id:input.getProductIds()) {
            Product product=products.selectById(id);
            require(product!=null && owner.equals(product.getCreateUserId()),"所选商品不属于当前店铺");
        }
        if(input.getAudience().startsWith("TAGS_")) for(Long id:input.getTagIds()) {
            CustomerTag tag=customerTags.selectById(id);
            require(tag!=null && owner.equals(tag.getUserId()),"所选标签不属于当前店铺");
        }
        Map<Long,MarketingProduct> originalRanges=new LinkedHashMap<>();
        if(existing!=null) for(MarketingProduct r:ranges.findByActivity(existing.getId())) originalRanges.put(r.getProductId(),r);
        MarketingActivity row=new MarketingActivity(); BeanUtils.copyProperties(input,row);
        row.setShopUserId(owner); row.setEnded(false); row.setUpdatedAt(LocalDateTime.now());
        if(existing==null) {
            row.setCreatedAt(row.getUpdatedAt()); row.setIssuedCount(0); row.setVersion(0L);
            row.setShareToken(UUID.randomUUID().toString().replace("-","")); activities.insert(row);
        } else {
            row.setShareToken(existing.getShareToken()); row.setIssuedCount(existing.getIssuedCount());
            row.setCreatedAt(existing.getCreatedAt()); row.setVersion(existing.getVersion()+1);
            activities.updateById(row);
            rules.deleteByActivity(row.getId()); ranges.deleteByActivity(row.getId()); tags.deleteByActivity(row.getId());
        }
        for(MarketingDefinition.Rule rule:input.getRules()) {
            MarketingRule r=new MarketingRule(); r.setActivityId(row.getId()); r.setThreshold(rule.getThreshold()); r.setBenefit(rule.getBenefit()); rules.insert(r);
        }
        if("PARTIAL".equals(input.getScope())) for(Long id:input.getProductIds()) {
            MarketingProduct r=originalRanges.get(id);
            if(r==null) r=new MarketingProduct();
            r.setId(null); r.setActivityId(row.getId()); r.setProductId(id); ranges.insert(r);
        }
        if("ALL".equals(input.getScope())) for(MarketingProduct r:originalRanges.values()) if(r.getSeckillPrice()!=null || Boolean.TRUE.equals(r.getSeckillEnded())) {
            r.setId(null); r.setActivityId(row.getId()); ranges.insert(r);
        }
        if(input.getAudience().startsWith("TAGS_")) for(Long id:input.getTagIds()) {
            MarketingTag r=new MarketingTag(); r.setActivityId(row.getId()); r.setTagId(id); tags.insert(r);
        }
        return view(row);
    }
    @Transactional(rollbackFor=Exception.class)
    public void end(Long owner,Long id) {
        login(owner); MarketingActivity row=owned(owner,activities.lockById(id));
        row.setEnded(true); row.setUpdatedAt(LocalDateTime.now()); activities.updateById(row);
    }
    @Transactional(rollbackFor=Exception.class)
    public void delete(Long owner,Long id) {
        login(owner); owned(owner,activities.selectById(id));
        rules.deleteByActivity(id); ranges.deleteByActivity(id); tags.deleteByActivity(id);
        activities.deleteById(id);
    }
    @Transactional(rollbackFor=Exception.class)
    public MarketingUserCoupon claim(Long user,Long id,String shareToken) {
        login(user);
        // All claims for this template serialize on the same row, including per-user counts.
        MarketingActivity row=required(activities.lockById(id));
        require("COUPON".equals(row.getCategory()),"该活动不是优惠券");
        require(active(row),"优惠券不在领取时间内");
        require(canParticipate(user,row,shareToken),"不在优惠券参与人群范围内");
        require(row.getIssuedCount()<row.getIssueTotal(),"优惠券已领完");
        int claimed=coupons.countClaims(id,user);
        require(claimed<row.getPerUserLimit(),"已达到每人限领数量");
        require(activities.incrementIssued(id)==1,"优惠券已领完");
        MarketingUserCoupon coupon=new MarketingUserCoupon(); coupon.setActivityId(id); coupon.setShopUserId(row.getShopUserId());
        coupon.setUserId(user); coupon.setClaimNumber(claimed+1); coupon.setClaimedAt(LocalDateTime.now()); coupon.setStatus("AVAILABLE");
        MarketingView snapshot=view(row); snapshot.setShareToken(null);
        coupon.setDefinitionSnapshot(JSONUtil.toJsonStr(snapshot)); coupons.insert(coupon);
        return coupon;
    }
    public Page<MarketingUserCoupon> claimRecords(Long owner,Long id,int page,int size) {
        login(owner); owned(owner,activities.selectById(id));
        return coupons.selectPage(new Page<>(Math.max(1,page),Math.min(100,Math.max(1,size))),
            new QueryWrapper<MarketingUserCoupon>().eq("activity_id",id).orderByDesc("id"));
    }
    public List<MarketingUserCoupon> userCoupons(Long user,Long shop) {
        login(user);
        return coupons.selectList(new QueryWrapper<MarketingUserCoupon>().eq("user_id",user).eq("shop_user_id",shop).orderByDesc("id"));
    }
    public MarketingView buyerDetail(Long user,Long id,String token) {
        MarketingActivity row=required(activities.selectById(id));
        require(canParticipate(user,row,token),"不在活动参与人群范围内");
        MarketingView result=view(row); result.setShareToken(null); return result;
    }
    public List<MarketingView> shopActivities(Long user,Long shop) {
        return shopActivities(user,shop,Collections.emptyMap());
    }
    public List<MarketingView> shopActivities(Long user,Long shop,Map<Long,MarketingActivity> locked) {
        QueryWrapper<MarketingActivity> query=new QueryWrapper<MarketingActivity>().eq("shop_user_id",shop).ne("audience","PRIVATE")
            .and(q -> q.eq("category","SECKILL").or(w -> w.eq("ended",false).le("starts_at",LocalDateTime.now()).gt("ends_at",LocalDateTime.now()))).orderByDesc("id");
        List<MarketingView> result=new ArrayList<>();
        for(MarketingActivity source:activities.selectList(query)) {
            MarketingActivity row=locked.getOrDefault(source.getId(),source);
            if(!canParticipate(user,row,null)) continue;
            MarketingView v=view(row,locked.containsKey(row.getId()));
            if(active(row) || "SECKILL".equals(row.getCategory()) && v.getProductOverrides().values().stream().anyMatch(this::independentActive)) {
                v.setShareToken(null); result.add(v);
            }
        }
        return result;
    }
    public boolean independentActive(MarketingProduct p) {
        LocalDateTime now=LocalDateTime.now();
        return p!=null && p.getSeckillPrice()!=null && !Boolean.TRUE.equals(p.getSeckillEnded()) && p.getSeckillStartsAt()!=null && p.getSeckillEndsAt()!=null && !now.isBefore(p.getSeckillStartsAt()) && now.isBefore(p.getSeckillEndsAt());
    }
    public MarketingView effectiveSeckill(MarketingView activity,Long productId) {
        MarketingProduct p=activity.getProductOverrides().get(productId);
        if(p==null || p.getSeckillPrice()==null && !Boolean.TRUE.equals(p.getSeckillEnded())) return "ONGOING".equals(activity.getStatus())?activity:null;
        if(!independentActive(p)) return null;
        MarketingView effective=new MarketingView(); BeanUtils.copyProperties(activity,effective);
        effective.setRuleType("FIXED_PRICE");effective.setPriceBasis("PRICE");
        effective.setStartsAt(p.getSeckillStartsAt());effective.setEndsAt(p.getSeckillEndsAt());effective.setStatus("ONGOING");
        effective.setRules(Collections.singletonList(new MarketingDefinition.Rule(java.math.BigDecimal.ZERO,p.getSeckillPrice())));
        effective.setProductPerUserLimit(p.getSeckillPerUserLimit());effective.setIndependentProductId(productId);
        return effective;
    }
    public MarketingProductSeckillSetting productSeckill(Long owner,Long productId) {
        login(owner); Product product=products.selectById(productId);
        require(product!=null && owner.equals(product.getCreateUserId()),"商品不属于当前店铺");
        List<MarketingView> matches=list(owner,"SECKILL").stream().filter(v -> "ALL".equals(v.getScope()) || v.getProductIds().contains(productId)).collect(Collectors.toList());
        MarketingView selected=matches.stream().filter(v -> effectiveSeckill(v,productId)!=null).findFirst().orElse(null);
        if(selected==null) selected=matches.stream().filter(v -> v.getProductOverrides().containsKey(productId)).findFirst().orElse(null);
        if(selected==null) selected=matches.stream().filter(v -> "UPCOMING".equals(v.getStatus())).findFirst().orElse(null);
        MarketingProductSeckillSetting result=new MarketingProductSeckillSetting();result.setProductId(productId);result.setShopUserId(owner);
        if(selected==null) return result;
        result.setActivityId(selected.getId());result.setStartsAt(selected.getStartsAt());result.setEndsAt(selected.getEndsAt());result.setPerUserLimit(selected.getPerUserLimit());result.setStatus(selected.getStatus());result.setEnded(selected.getEnded());result.setIndependent(false);
        if("FIXED_PRICE".equals(selected.getRuleType())) result.setPrice(selected.getRules().get(0).getBenefit());
        MarketingProduct p=selected.getProductOverrides().get(productId);
        if(p!=null) {
            result.setIndependent(true);result.setPrice(p.getSeckillPrice());result.setStartsAt(p.getSeckillStartsAt());result.setEndsAt(p.getSeckillEndsAt());result.setPerUserLimit(p.getSeckillPerUserLimit());result.setEnded(p.getSeckillEnded());
            result.setStatus(Boolean.TRUE.equals(p.getSeckillEnded()) || !LocalDateTime.now().isBefore(p.getSeckillEndsAt())?"ENDED":LocalDateTime.now().isBefore(p.getSeckillStartsAt())?"UPCOMING":"ONGOING");
        }
        return result;
    }
    @Transactional(rollbackFor=Exception.class)
    public MarketingProductSeckillSetting saveProductSeckill(Long owner,Long productId,MarketingProductSeckillSetting input) {
        login(owner);Product product=products.selectById(productId);
        require(product!=null && owner.equals(product.getCreateUserId()),"商品不属于当前店铺");
        require(input!=null && input.getPrice()!=null && input.getPrice().signum()>=0 && input.getPrice().scale()<=2,"请输入有效的一口秒杀价，最多两位小数");
        require(input.getStartsAt()!=null && input.getEndsAt()!=null && input.getEndsAt().isAfter(input.getStartsAt()),"结束时间必须晚于开始时间");
        require(input.getPerUserLimit()==null || input.getPerUserLimit()>0,"每人限购必须为正整数或不限购");
        Long activityId=input.getActivityId();
        if(activityId==null) {
            MarketingDefinition d=new MarketingDefinition();d.setCategory("SECKILL");d.setRuleType("FIXED_PRICE");d.setTitle("限时秒杀火热开启，超值好物超低直降，稀缺库存手慢无！");d.setScope("PARTIAL");d.setProductIds(Collections.singletonList(productId));d.setAudience("ALL");d.setPriceBasis("PRICE");d.setStartsAt(input.getStartsAt());d.setEndsAt(input.getEndsAt());d.setPerUserLimit(input.getPerUserLimit());d.setRules(Collections.singletonList(new MarketingDefinition.Rule(java.math.BigDecimal.ZERO,input.getPrice())));
            activityId=save(owner,d).getId();
        }
        MarketingActivity activity=owned(owner,activities.lockById(activityId));
        require("SECKILL".equals(activity.getCategory()),"所选活动不是秒杀活动");
        List<MarketingProduct> rows=ranges.lockByActivity(activityId);
        require("ALL".equals(activity.getScope()) || rows.stream().anyMatch(r -> productId.equals(r.getProductId())),"商品不在所选活动中");
        MarketingProduct row=rows.stream().filter(r -> productId.equals(r.getProductId())).findFirst().orElse(null);
        if(row==null){row=new MarketingProduct();row.setActivityId(activityId);row.setProductId(productId);}
        row.setSeckillPrice(input.getPrice());row.setSeckillStartsAt(input.getStartsAt());row.setSeckillEndsAt(input.getEndsAt());row.setSeckillPerUserLimit(input.getPerUserLimit());row.setSeckillEnded(Boolean.TRUE.equals(input.getEnded()));
        if(row.getId()==null)ranges.insert(row);else ranges.updateSeckill(row);
        if("FIXED_PRICE".equals(activity.getRuleType()) && "PARTIAL".equals(activity.getScope()) && rows.size()==1 && productId.equals(rows.get(0).getProductId())) {
            activity.setStartsAt(input.getStartsAt());activity.setEndsAt(input.getEndsAt());activity.setPerUserLimit(input.getPerUserLimit());activity.setEnded(Boolean.TRUE.equals(input.getEnded()));activities.syncProductSeckill(activity);
            List<MarketingRule> rr=rules.findByActivity(activityId);require(rr.size()==1,"秒杀规则数据有误");MarketingRule rule=rr.get(0);rule.setBenefit(input.getPrice());rules.updateById(rule);
        }
        return productSeckill(owner,productId);
    }
    @Transactional(rollbackFor=Exception.class)
    public MarketingProductSeckillSetting endProductSeckill(Long owner,Long productId,Long activityId) {
        login(owner);Product product=products.selectById(productId);
        require(product!=null && owner.equals(product.getCreateUserId()),"商品不属于当前店铺");
        MarketingActivity activity=owned(owner,activities.lockById(activityId));require("SECKILL".equals(activity.getCategory()),"所选活动不是秒杀活动");
        List<MarketingProduct> rows=ranges.lockByActivity(activityId);
        require("ALL".equals(activity.getScope()) || rows.stream().anyMatch(r -> productId.equals(r.getProductId())),"商品不在所选活动中");
        MarketingProduct row=rows.stream().filter(r -> productId.equals(r.getProductId())).findFirst().orElse(null);
        if(row==null){row=new MarketingProduct();row.setActivityId(activityId);row.setProductId(productId);}
        if(row.getSeckillStartsAt()==null)row.setSeckillStartsAt(activity.getStartsAt());
        if(row.getSeckillEndsAt()==null)row.setSeckillEndsAt(activity.getEndsAt());
        if(row.getSeckillPrice()==null && "FIXED_PRICE".equals(activity.getRuleType()))row.setSeckillPrice(rules.findByActivity(activityId).get(0).getBenefit());
        row.setSeckillEnded(true);
        if(row.getId()==null)ranges.insert(row);else ranges.updateSeckill(row);
        if("FIXED_PRICE".equals(activity.getRuleType()) && "PARTIAL".equals(activity.getScope()) && rows.size()==1 && productId.equals(rows.get(0).getProductId())) {
            activity.setEnded(true);activities.syncProductSeckill(activity);
        }
        return productSeckill(owner,productId);
    }
    public boolean canParticipate(Long user,MarketingActivity row,String token) {
        if(user!=null && user.equals(row.getShopUserId())) return true;
        if("PRIVATE".equals(row.getAudience())) return token!=null && token.equals(row.getShareToken());
        if(user==null || !follows.isFollowing(user,row.getShopUserId())) return false;
        if("ALL".equals(row.getAudience())) return true;
        List<Long> tagIds=tags.findTagIds(row.getId());
        boolean included=!tagIds.isEmpty() && members.countCustomerInTags(user,tagIds)>0;
        return "TAGS_INCLUDE".equals(row.getAudience()) ? included : "TAGS_EXCLUDE".equals(row.getAudience()) && !included;
    }
    public boolean active(MarketingActivity row) {
        LocalDateTime now=LocalDateTime.now();
        return !Boolean.TRUE.equals(row.getEnded()) && !now.isBefore(row.getStartsAt()) && now.isBefore(row.getEndsAt());
    }
    public MarketingView view(MarketingActivity row) { return view(row,false); }
    private MarketingView view(MarketingActivity row,boolean currentRead) {
        MarketingView v=new MarketingView(); BeanUtils.copyProperties(row,v);
        v.setRules(rules.findByActivity(row.getId()).stream().map(r -> new MarketingDefinition.Rule(r.getThreshold(),r.getBenefit())).collect(Collectors.toList()));
        List<MarketingProduct> productRows=currentRead?ranges.lockByActivity(row.getId()):ranges.findByActivity(row.getId());
        v.setProductIds(productRows.stream().map(MarketingProduct::getProductId).collect(Collectors.toList())); v.setTagIds(tags.findTagIds(row.getId()));
        for(MarketingProduct p:productRows) if(p.getSeckillPrice()!=null || Boolean.TRUE.equals(p.getSeckillEnded()))v.getProductOverrides().put(p.getProductId(),p);
        v.setStatus(Boolean.TRUE.equals(row.getEnded()) || !LocalDateTime.now().isBefore(row.getEndsAt()) ? "ENDED" : LocalDateTime.now().isBefore(row.getStartsAt()) ? "UPCOMING" : "ONGOING");
        return v;
    }
    private MarketingActivity owned(Long owner,MarketingActivity row) {
        required(row); if(!owner.equals(row.getShopUserId())) throw new BusinessException(403,"没有权限操作该活动"); return row;
    }
    private MarketingActivity required(MarketingActivity row) { if(row==null) throw new BusinessException(404,"活动不存在"); return row; }
    private void login(Long user) { if(user==null) throw new BusinessException(401,"未登录"); }
    private void require(boolean ok,String message) { if(!ok) throw new BusinessException(400,message); }
}
