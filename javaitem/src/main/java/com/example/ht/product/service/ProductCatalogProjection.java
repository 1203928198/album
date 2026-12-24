package com.example.ht.product.service;

import cn.hutool.json.*;
import com.example.ht.doc.entity.SysDoc;
import com.example.ht.product.document.ProductDocument;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductCatalogProjectionMapper;
import com.example.ht.product.util.ProductVisibility;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Calculate once on writes/backfill, not once per candidate on every search. */
@Component
@RequiredArgsConstructor
public class ProductCatalogProjection {
    public static final int VERSION = 1;
    private static final Pattern VIDEO = Pattern.compile("[.](mp4|mov|m4v|avi|mkv|3gp|webm)([?#]|$)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PRICE = Pattern.compile("([¥￥]\\s*[0-9]+|[0-9]+([.][0-9]+)?\\s*元|(售价|拿货价|批发价|价格|单价|代发价|打包价)\\s*[:：]?\\s*[0-9]+)");
    private final ProductCatalogProjectionMapper mapper;

    public static Map<String,Object> mapping() {
        Map<String,Object> fields=new LinkedHashMap<>();
        for(String name:Arrays.asList("catalogVersion","galleryImageCount","galleryVideoCount","detailImageCount","detailVideoCount"))fields.put(name,Collections.singletonMap("type","integer"));
        for(String name:Arrays.asList("catalogName","catalogDescription","catalogProductCode","catalogBarcode"))fields.put(name,Collections.singletonMap("type","wildcard"));
        for(String name:Arrays.asList("hasPriceText","hasDescription"))fields.put(name,Collections.singletonMap("type","boolean"));
        for(String name:Arrays.asList("catalogSortName","searchCode","viewer","catalogCategoryIds","catalogSourceIds","catalogSourceUserIds"))fields.put(name,Collections.singletonMap("type","keyword"));
        fields.put("viewerUserIds",Collections.singletonMap("type","long"));
        return Collections.singletonMap("properties",fields);
    }

    public void apply(List<Product> products, List<ProductDocument> documents, Map<Long,SysDoc> media) {
        if (documents.isEmpty()) return;
        // Storage totals exclude deleted files. Search keeps the former function's historical MIME
        // interpretation, so resolve only IDs missing from the storage metadata batch separately.
        Map<Long,SysDoc> searchMedia=new HashMap<>(media);
        LinkedHashSet<Long> missingMedia=new LinkedHashSet<>();
        for(Product p:products)if(p!=null) {
            if(p.getMainImageDocId()!=null&&!media.containsKey(p.getMainImageDocId()))missingMedia.add(p.getMainImageDocId());
            for(String raw:Arrays.asList(p.getImageDocIds(),p.getDetailDocIds()))for(String id:ids(raw))if(!media.containsKey(Long.valueOf(id)))missingMedia.add(Long.valueOf(id));
        }
        List<Long> missing=new ArrayList<>(missingMedia);
        for(int i=0;i<missing.size();i+=500)for(Map<String,Object> row:mapper.media(missing.subList(i,Math.min(i+500,missing.size())))) {
            SysDoc doc=new SysDoc();doc.setId(((Number)row.get("docId")).longValue());doc.setMimeType((String)row.get("mimeType"));searchMedia.put(doc.getId(),doc);
        }
        List<Long> ids = documents.stream().map(ProductDocument::getId).collect(Collectors.toList());
        Map<Long,List<Long>> viewers = new HashMap<>(); Map<Long,String> codes = new HashMap<>();
        for (int i=0;i<ids.size();i+=500) {
            List<Long> batch=ids.subList(i,Math.min(i+500,ids.size()));
            for (Map<String,Object> row:mapper.viewers(batch)) viewers.computeIfAbsent(((Number)row.get("productId")).longValue(),key->new ArrayList<>()).add(((Number)row.get("userId")).longValue());
            for (Map<String,Object> row:mapper.codes(batch)) codes.put(((Number)row.get("productId")).longValue(),String.valueOf(row.get("code")));
        }
        Map<Long,Product> byId=products.stream().filter(Objects::nonNull).filter(p->p.getId()!=null).collect(Collectors.toMap(Product::getId,p->p,(a,b)->b));
        for (ProductDocument doc:documents) {
            Product product=byId.get(doc.getId());
            doc.setCatalogName(product.getName());doc.setCatalogDescription(product.getDescription());
            doc.setCatalogSortName(product.getName());
            doc.setCatalogProductCode(product.getProductCode());doc.setCatalogBarcode(product.getBarcode());
            String gallery=product.getImageList(), galleryIds=product.getImageDocIds();
            if (empty(gallery)&&empty(galleryIds)) {
                gallery=product.getMainImage();
                galleryIds=product.getMainImageDocId()==null?null:"["+product.getMainImageDocId()+"]";
            }
            int[] galleryCounts=count(gallery,galleryIds,searchMedia), detailCounts=count(product.getDetailList(),product.getDetailDocIds(),searchMedia);
            doc.setGalleryImageCount(galleryCounts[0]);doc.setGalleryVideoCount(galleryCounts[1]);
            doc.setDetailImageCount(detailCounts[0]);doc.setDetailVideoCount(detailCounts[1]);
            doc.setHasDescription(product.getDescription()!=null&&!product.getDescription().trim().isEmpty());
            doc.setHasPriceText(product.getDescription()!=null&&PRICE.matcher(product.getDescription()).find());
            try {doc.setViewer(ProductVisibility.normalize(product.getViewer()));}
            catch(com.example.ht.exception.BusinessException invalid){doc.setViewer("1");}
            doc.setViewerUserIds(viewers.getOrDefault(doc.getId(),Collections.emptyList()));
            doc.setSearchCode(codes.get(doc.getId()));
            doc.setCatalogCategoryIds(ids(product.getCategoryList()));doc.setCatalogSourceIds(ids(product.getSourceList()));
            doc.setCatalogSourceUserIds(ids(doc.getSourceUserId()));
            doc.setCatalogVersion(VERSION);
        }
    }
    private static boolean empty(String value) {return value==null||Arrays.asList("","[]","null").contains(value.trim());}
    private static List<?> array(String value) {
        if(empty(value))return Collections.emptyList();
        if(value.trim().startsWith("\""))try{return Collections.singletonList(JSONUtil.parseArray("["+value+"]").get(0));}catch(RuntimeException ignored){/* retain legacy raw value */}
        try {Object parsed=JSONUtil.parse(value);if(parsed instanceof JSONArray)return (JSONArray)parsed;return Collections.singletonList(parsed);}
        catch(RuntimeException invalid){return Collections.singletonList(value);}
    }
    /** Same positional pairing as feedback_media_count: URLs and doc IDs describe the same media. */
    public static int[] count(String raw,String rawIds,Map<Long,SysDoc> media) {
        List<?> items=array(raw),docs=Collections.emptyList();int[] count={0,0};
        if(rawIds!=null&&rawIds.trim().startsWith("["))try{docs=JSONUtil.parseArray(rawIds);}catch(RuntimeException ignored){/* invalid IDs were ignored by the SQL function */}
        for(int i=0;i<Math.max(items.size(),docs.size());i++) {
            Object item=i<items.size()?items.get(i):null;String url="",kind="";
            if(item instanceof CharSequence)url=item.toString();
            else if(item instanceof JSONObject) {
                JSONObject object=(JSONObject)item;
                url=first(object,"fileUrl","url","path","filePath");kind=first(object,"fileType","type","mimeType").toLowerCase(Locale.ROOT);
            }
            if(i<docs.size()&&docs.get(i)!=null&&String.valueOf(docs.get(i)).matches("[0-9]+")) {
                SysDoc doc=media.get(Long.valueOf(String.valueOf(docs.get(i))));
                if(doc!=null&&doc.getMimeType()!=null)kind=doc.getMimeType().toLowerCase(Locale.ROOT);
            }
            if((!url.trim().isEmpty()&&!"null".equals(url))||kind.startsWith("image/")||kind.startsWith("video/"))
                count[("video".equals(kind)||kind.startsWith("video/")||VIDEO.matcher(url).find())?1:0]++;
        }
        return count;
    }
    private static String first(JSONObject object,String...keys) {for(String key:keys){String value=object.getStr(key);if(value!=null&&!value.isEmpty()&&!"null".equals(value))return value;}return "";}
    public static List<String> ids(String value) {
        LinkedHashSet<String> ids=new LinkedHashSet<>();
        for(Object item:array(value)) {
            Object id=item instanceof JSONObject?((JSONObject)item).get("id"):item;
            if(id!=null)for(String token:String.valueOf(id).split(","))if(token.trim().matches("[0-9]+")) {
                try {ids.add(String.valueOf(Long.parseLong(token.trim())));}catch(NumberFormatException invalidLegacyId){/* cannot reference a signed BIGINT primary key */}
            }
        }
        return new ArrayList<>(ids);
    }
}
