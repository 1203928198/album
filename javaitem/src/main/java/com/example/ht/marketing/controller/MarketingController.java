package com.example.ht.marketing.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.common.Result;
import com.example.ht.exception.BusinessException;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.marketing.dto.*;
import com.example.ht.marketing.entity.MarketingUserCoupon;
import com.example.ht.marketing.service.MarketingService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/marketing") @RequiredArgsConstructor
public class MarketingController {
    private final MarketingService service;
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.ht.marketing.service.MarketingCatalogService catalog;
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.ht.marketing.service.MarketingShareService share;
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.ht.marketing.service.MarketingOrderBindingService orderBinding;
    @GetMapping("/order/{orderNo}")
    public Result<MarketingQuote> orderDetail(@PathVariable String orderNo) {
        return Result.success(orderBinding.orderDetail(orderNo,user()));
    }
    @GetMapping("/qrcode/{id}")
    public Result<String> qrcode(@PathVariable Long id,@RequestParam(required=false) String shareToken) {
        return Result.success(share.qrcode(user(),id,shareToken));
    }
    @GetMapping("/shortlink/{id}")
    public Result<String> shortLink(@PathVariable Long id,@RequestParam(required=false) String shareToken) {
        return Result.success(share.shortLink(user(),id,shareToken));
    }
    @GetMapping("/scene/{token}")
    public Result<MarketingView> scene(@PathVariable String token) {
        return Result.success(share.scene(SecurityUserUtil.currentUserIdOrNull(),token));
    }
    @GetMapping("/products/{id}")
    public Result<Page<MarketingCatalogProduct>> products(@PathVariable Long id,@RequestParam(required=false) String shareToken,
                                                        @RequestParam(defaultValue="1") int page,@RequestParam(defaultValue="20") int size) {
        return Result.success(catalog.products(SecurityUserUtil.currentUserIdOrNull(),id,shareToken,page,size));
    }
    @PostMapping("/shop/{shopUserId}/sku-prices")
    public Result<java.util.Map<Long,List<MarketingCatalogProduct.Variant>>> shopSkuPrices(@PathVariable Long shopUserId,@RequestBody List<Long> productIds) {
        return Result.success(catalog.shopSkuPrices(SecurityUserUtil.currentUserIdOrNull(),shopUserId,productIds));
    }
    @PostMapping("/shop/{shopUserId}/prices")
    public Result<java.util.Map<Long,String>> shopPrices(@PathVariable Long shopUserId,@RequestBody List<Long> productIds) {
        return Result.success(catalog.shopPrices(SecurityUserUtil.currentUserIdOrNull(),shopUserId,productIds));
    }
    @GetMapping("/merchant/product/{productId}/seckill")
    public Result<MarketingProductSeckillSetting> productSeckill(@PathVariable Long productId) { return Result.success(service.productSeckill(user(),productId)); }
    @PostMapping("/merchant/product/{productId}/seckill")
    public Result<MarketingProductSeckillSetting> saveProductSeckill(@PathVariable Long productId,@RequestBody MarketingProductSeckillSetting input) { return Result.success(service.saveProductSeckill(user(),productId,input)); }
    @PostMapping("/merchant/product/{productId}/seckill/end")
    public Result<MarketingProductSeckillSetting> endProductSeckill(@PathVariable Long productId,@RequestBody MarketingProductSeckillSetting input) { return Result.success(service.endProductSeckill(user(),productId,input.getActivityId())); }
    @GetMapping("/merchant/list")
    public Result<List<MarketingView>> list(@RequestParam(required=false) String category) {
        return Result.success(service.list(user(),category));
    }
    @GetMapping("/merchant/detail/{id}")
    public Result<MarketingView> detail(@PathVariable Long id) { return Result.success(service.detail(user(),id)); }
    @PostMapping("/merchant/save")
    public Result<MarketingView> save(@RequestBody MarketingDefinition input) { return Result.success(service.save(user(),input)); }
    @PostMapping("/merchant/end/{id}")
    public Result<Void> end(@PathVariable Long id) { service.end(user(),id); return Result.success(); }
    @PostMapping("/merchant/delete/{id}")
    public Result<Void> delete(@PathVariable Long id) { service.delete(user(),id); return Result.success(); }
    @GetMapping("/merchant/claims/{id}")
    public Result<Page<MarketingUserCoupon>> claims(@PathVariable Long id,@RequestParam(defaultValue="1") int page,
                                                   @RequestParam(defaultValue="20") int size) {
        return Result.success(service.claimRecords(user(),id,page,size));
    }
    @PostMapping("/claim/{id}")
    public Result<MarketingUserCoupon> claim(@PathVariable Long id,@RequestParam(required=false) String shareToken) {
        return Result.success(service.claim(user(),id,shareToken));
    }
    @GetMapping("/coupons/{shopUserId}")
    public Result<List<MarketingUserCoupon>> coupons(@PathVariable Long shopUserId) {
        return Result.success(service.userCoupons(user(),shopUserId));
    }
    @GetMapping("/detail/{id}")
    public Result<MarketingView> buyerDetail(@PathVariable Long id,@RequestParam(required=false) String shareToken) {
        return Result.success(service.buyerDetail(SecurityUserUtil.currentUserIdOrNull(),id,shareToken));
    }
    @GetMapping("/shop/{shopUserId}")
    public Result<List<MarketingView>> shopActivities(@PathVariable Long shopUserId) {
        return Result.success(service.shopActivities(SecurityUserUtil.currentUserIdOrNull(),shopUserId));
    }
    private Long user() {
        Long user=SecurityUserUtil.currentUserIdOrNull();
        if(user==null) throw new BusinessException(401,"未登录"); return user;
    }
}
