package com.example.ht.marketing.pricing;

import com.example.ht.exception.BusinessException;
import com.example.ht.product.entity.Product;
import cn.hutool.json.JSONUtil;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Component
public class MarketingProductPriceResolver {
    private static final String[] KEYS={"price","price1","price2","price3","price4"};
    public String canonicalSpec(Product product,String spec) {
        Map<?,?> selected=selectedSpec(product,spec);
        if(selected==null) return spec==null?null:normalize(spec);
        String label=Objects.toString(selected.get("specValue"),"");
        Object sub=selected.get("subSpecValue");
        if(sub!=null && !sub.toString().trim().isEmpty()) label+=" / "+sub;
        return normalize(label);
    }
    public BigDecimal resolve(Product product,String spec,String basis) {
        Objects.requireNonNull(product);
        List<BigDecimal> prices=new ArrayList<>();
        Map<?,?> selected=selectedSpec(product,spec);
        if(selected==null) prices.addAll(Arrays.asList(product.getPriceNum(),product.getPrice1Num(),product.getPrice2Num(),product.getPrice3Num(),product.getPrice4Num()));
        else for(String key:KEYS) prices.add(decimal(selected.get(key)));
        if("HIGHEST".equals(basis)) return prices.stream().map(this::valid).filter(Objects::nonNull).max(BigDecimal::compareTo).orElse(null);
        for(int i=0;i<KEYS.length;i++) if(KEYS[i].toUpperCase(Locale.ROOT).equals(basis)) return valid(prices.get(i));
        throw new BusinessException(400,"价格基准无效");
    }
    public void requireStock(Product product,String spec,long quantity) {
        if(product.getInventory()!=null && product.getInventory()<quantity) throw new BusinessException(400,"商品库存不足");
        Map<?,?> selected=selectedSpec(product,spec);
        if(selected!=null && selected.get("stock")!=null && decimal(selected.get("stock")).compareTo(BigDecimal.valueOf(quantity))<0)
            throw new BusinessException(400,"商品规格库存不足");
    }
    private Map<?,?> selectedSpec(Product product,String spec) {
        String json=product.getSpecDetailList();
        if(json==null || json.trim().isEmpty() || "[]".equals(json.trim())) return null;
        List<Map> specs;
        try { specs=JSONUtil.parseArray(json).toList(Map.class); }
        catch(RuntimeException e) { throw new BusinessException(400,"商品规格数据无效，请联系店主"); }
        if(specs.isEmpty()) return null;
        if(spec==null || spec.trim().isEmpty()) throw new BusinessException(400,"请选择商品规格");
        String wanted=normalize(spec);
        String wantedValues=specValues(wanted);
        Map<?,?> found=null;
        for(Map<?,?> row:specs) {
            Object main=row.get("specValue"), sub=row.get("subSpecValue");
            String label=main==null ? "" : main.toString();
            if(sub!=null && !sub.toString().trim().isEmpty()) label+=" / "+sub;
            if(wanted.equals(normalize(label)) || wantedValues.equals(specValues(label))) {
                if(found!=null) throw new BusinessException(400,"商品规格重复，请联系店主");
                found=row;
            }
        }
        if(found==null) throw new BusinessException(400,"商品规格不存在，请重新选择");
        return found;
    }
    private String normalize(String value) { return String.join(" / ",Arrays.stream(value.split("/",-1)).map(String::trim).toArray(String[]::new)); }
    private String specValues(String value) { return String.join(" / ",Arrays.stream(value.split("/",-1)).map(String::trim).sorted().toArray(String[]::new)); }
    private BigDecimal decimal(Object n) {
        if(n==null || n.toString().trim().isEmpty()) return null;
        try { return new BigDecimal(n.toString()); }
        catch(NumberFormatException e) { throw new BusinessException(400,"商品价格数据无效，请联系店主"); }
    }
    private BigDecimal valid(BigDecimal n) { return n==null || n.signum()<0 ? null : n.setScale(2,RoundingMode.HALF_UP); }
}
