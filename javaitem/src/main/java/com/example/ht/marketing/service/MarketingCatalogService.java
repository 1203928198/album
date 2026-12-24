package com.example.ht.marketing.service;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.marketing.dto.*;
import com.example.ht.marketing.pricing.MarketingProductPriceResolver;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.exception.BusinessException;
import com.example.ht.doc.service.SysDocService;
import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.stream.Collectors;

@Service @RequiredArgsConstructor
public class MarketingCatalogService {
    private final MarketingService marketing;
    private final ProductMapper productMapper;
    private final MarketingQuoteService quotes;
    private final MarketingProductPriceResolver prices;
    private final SysDocService docs;
    private final com.example.ht.product.service.ProductPriceService pricePermissions;
    public Page<MarketingCatalogProduct> products(Long user,Long activityId,String token,int number,int size) {
        MarketingView activity=marketing.buyerDetail(user,activityId,token);
        Page<MarketingCatalogProduct> result=new Page<>(Math.max(1,number),Math.min(50,Math.max(1,size)));
        if(!"ALL".equals(activity.getScope()) && activity.getProductIds().isEmpty()) return result;
        QueryWrapper<Product> filter=new QueryWrapper<Product>().eq("create_user_id",activity.getShopUserId()).eq("status",1).orderByDesc("id");
        if(!"ALL".equals(activity.getScope())) filter.in("id",activity.getProductIds());
        IPage<Product> source=productMapper.selectPage(new Page<Product>(result.getCurrent(),result.getSize()),filter);
        List<MarketingView> flashes=marketing.shopActivities(user,activity.getShopUserId()).stream().filter(a -> "SECKILL".equals(a.getCategory())).collect(Collectors.toList());
        Map<Long,List<String>> images=resolveImages(source.getRecords());
        result.setTotal(source.getTotal()); result.setRecords(source.getRecords().stream().map(p -> sanitize(p,user,flashes,images.get(p.getId()))).collect(Collectors.toList())); return result;
    }
    /** Display-only flash prices; original product fields remain untouched. */
    public Map<Long,String> shopPrices(Long user,Long shop,List<Long> productIds) {
        Map<Long,String> result=new LinkedHashMap<>();
        for(Map.Entry<Long,List<MarketingCatalogProduct.Variant>> entry:shopSkuPrices(user,shop,productIds).entrySet()) {
            List<java.math.BigDecimal> values=entry.getValue().stream().map(MarketingCatalogProduct.Variant::getPrice).filter(Objects::nonNull).collect(Collectors.toList());
            if(values.isEmpty()) continue;
            java.math.BigDecimal min=Collections.min(values),max=Collections.max(values);
            result.put(entry.getKey(),min.compareTo(max)==0?min.toPlainString():min.toPlainString()+" ~ "+max.toPlainString());
        }
        return result;
    }
    /** SKU display prices do not validate purchase quantity, stock or accumulated quota. */
    public Map<Long,List<MarketingCatalogProduct.Variant>> shopSkuPrices(Long user,Long shop,List<Long> productIds) {
        if(productIds==null || productIds.size()>100 || productIds.stream().anyMatch(id -> id==null || id<=0))
            throw new BusinessException(400,"商品价格查询最多100个有效商品");
        Map<Long,List<MarketingCatalogProduct.Variant>> result=new LinkedHashMap<>();
        if(productIds.isEmpty()) return result;
        List<MarketingView> flashes=marketing.shopActivities(user,shop).stream().filter(a -> "SECKILL".equals(a.getCategory())).collect(Collectors.toList());
        if(flashes.isEmpty()) return result;
        List<Product> products=productMapper.selectList(new QueryWrapper<Product>().eq("create_user_id",shop).eq("status",1).in("id",new LinkedHashSet<>(productIds)));
        for(Product product:products) {
            if(flashes.stream().noneMatch(a -> "ALL".equals(a.getScope()) || a.getProductIds().contains(product.getId()))) continue;
            List<MarketingCatalogProduct.Variant> variants=sanitize(product,user,flashes,Collections.emptyList()).getVariants();
            if(variants.stream().anyMatch(v -> v.getSeckillActivityId()!=null)) result.put(product.getId(),variants);
        }
        return result;
    }
    private Map<Long,List<String>> resolveImages(List<Product> products) {
        Map<Long,List<String>> images=new HashMap<>();
        Map<Long,List<Long>> productDocs=new LinkedHashMap<>();
        Set<Long> allDocs=new LinkedHashSet<>();
        for(Product p:products) {
            List<String> urls=new ArrayList<>();
            try {
                if(p.getImageList()!=null && !p.getImageList().trim().isEmpty()) {
                    String raw=p.getImageList().trim();
                    urls=raw.startsWith("[")?JSONUtil.parseArray(raw).toList(String.class):Arrays.asList(raw.split(","));
                }
                if(urls.isEmpty() && p.getImageDocIds()!=null && !p.getImageDocIds().trim().isEmpty()) {
                    List<Long> ids=JSONUtil.parseArray(p.getImageDocIds()).toList(Long.class);
                    productDocs.put(p.getId(),ids); allDocs.addAll(ids);
                }
            } catch(RuntimeException e) { throw new BusinessException(400,"商品图片数据无效"); }
            images.put(p.getId(),urls);
        }
        if(!allDocs.isEmpty()) {
            Map<Long,String> resolved=docs.resolveAccessUrlByIds(new ArrayList<>(allDocs));
            for(Map.Entry<Long,List<Long>> entry:productDocs.entrySet()) {
                List<String> urls=new ArrayList<>();
                for(Long id:entry.getValue()) {
                    String url=resolved.get(id);
                    if(url!=null && !url.trim().isEmpty()) urls.add(url);
                }
                images.put(entry.getKey(),urls);
            }
        }
        return images;
    }
    private MarketingCatalogProduct sanitize(Product p,Long user,List<MarketingView> flashes,List<String> images) {
        MarketingCatalogProduct result=new MarketingCatalogProduct(); result.setId(p.getId()); result.setName(p.getName()); result.setImages(images);
        Product visible=new Product();
        org.springframework.beans.BeanUtils.copyProperties(p,visible);
        pricePermissions.applyDetailVisibility(visible,user);
        boolean originalVisible=Boolean.TRUE.equals(visible.getPriceVisible());
        List<Map> specs=new ArrayList<>();
        if(p.getSpecDetailList()!=null && !p.getSpecDetailList().trim().isEmpty()) {
            try { specs=JSONUtil.parseArray(p.getSpecDetailList()).toList(Map.class); }
            catch(RuntimeException e) { throw new BusinessException(400,"商品规格数据无效"); }
        }
        if(specs.isEmpty()) result.getVariants().add(variant(p,"",p.getInventory()==null?null:p.getInventory().longValue(),flashes,originalVisible));
        else for(Map spec:specs) {
            String label=Objects.toString(spec.get("specValue"),"");
            if(spec.get("subSpecValue")!=null && !spec.get("subSpecValue").toString().trim().isEmpty()) label+=" / "+spec.get("subSpecValue");
            Long stock=null;
            if(spec.get("stock")!=null) {
                try { stock=Long.valueOf(spec.get("stock").toString()); }
                catch(NumberFormatException e) { throw new BusinessException(400,"商品库存信息有误，请联系店主"); }
            }
            result.getVariants().add(variant(p,label,stock,flashes,originalVisible));
        }
        return result;
    }
    private MarketingCatalogProduct.Variant variant(Product p,String spec,Long stock,List<MarketingView> flashes,boolean originalVisible) {
        MarketingCatalogProduct.Variant result=new MarketingCatalogProduct.Variant(); result.setLabel(spec); result.setStock(stock);
        result.setOriginalPrice(originalVisible?prices.resolve(p,spec,"PRICE"):null); result.setPrice(result.getOriginalPrice());
        for(MarketingView a:flashes) {
            if(!"ALL".equals(a.getScope()) && !a.getProductIds().contains(p.getId())) continue;
            java.math.BigDecimal price=quotes.seckillPrice(p,spec,a);
            if(price!=null) {
                result.setPrice(price);result.setSeckillActivityId(a.getId());
                MarketingView effective=marketing.effectiveSeckill(a,p.getId());
                if(effective.getIndependentProductId()!=null){result.setSeckillStartsAt(effective.getStartsAt());result.setSeckillEndsAt(effective.getEndsAt());result.setSeckillPerUserLimit(effective.getProductPerUserLimit());}
                break;
            }
        }
        return result;
    }
}
