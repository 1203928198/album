package com.example.ht.feedback;

import com.example.ht.product.dto.ProductPageResult;
import com.example.ht.product.service.ProductCatalogEsSearch;
import com.example.ht.product.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import javax.servlet.http.HttpServletRequest;
import java.util.*;

/** HTTP adapter for content filters and generated search codes that need the new ES projection. */
@Service
@RequiredArgsConstructor
public class FeedbackCatalogSearch {
    private final ProductCatalogEsSearch catalog;
    private final ProductService products;
    public ProductPageResult requested(Long shop,Long visitor,boolean followed) {
        if(!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes))return null;
        HttpServletRequest request=((ServletRequestAttributes)RequestContextHolder.getRequestAttributes()).getRequest();
        Map<String,String> params=new HashMap<>();request.getParameterMap().forEach((key,values)->{if(values.length>0)params.put(key,values[0]);});
        if(!active(params))return null;
        if(request.getRequestURI().endsWith("/pinned")){params.put("pinnedOnly","true");params.remove("excludePinned");params.putIfAbsent("sortType","updated");}
        return search(params,shop,visitor,followed);
    }
    public static boolean active(Map<String,String> p) {
        // Ordinary keywords must keep the existing ES path: historical documents do not
        // necessarily have catalogVersion or the catalog* search fields yet.
        return FeedbackSearchData.normalizedSearchCode(p.get("keyword")) != null
                || Arrays.asList("hasVideo","minImages","maxImages","hasPriceText","textOnly")
                .stream().anyMatch(k -> ProductCatalogEsSearch.present(p,k));
    }
    public ProductPageResult search(Map<String,String> p,Long shop,Long viewer,boolean followed) {
        ProductPageResult result=catalog.search(p,shop,viewer,followed);
        products.prepareFeedbackSearchResults(result.getProducts(),viewer);
        return result;
    }
}
