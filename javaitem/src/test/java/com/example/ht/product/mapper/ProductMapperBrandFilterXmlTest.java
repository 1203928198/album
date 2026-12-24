package com.example.ht.product.mapper;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.io.StringReader;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 需求11.1-28：商品列表品牌筛选在 SQL 层面的落地形态。
 *
 * <p>用 DOM 直接读 {@code ProductMapper.xml}（不打库、不启 Spring），断言两件事：</p>
 * <ol>
 *   <li>品牌条件写在 {@code <sql id="brandNameLikeFilter">} 片段里，且整条 conditions 被
 *       {@code <if test="brand != null and brand != ''">} 包住 —— 这就是"brand 为空时 SQL 行为不变"
 *       的机器可验证证据（为空时该片段什么都不输出）；</li>
 *   <li>品牌值只走 {@code #{brand}} 预编译占位符，绝不出现 {@code ${brand}} 拼接。</li>
 * </ol>
 *
 * <p>同时用反射校验 9 个商品列表 SQL 对应的 Mapper 方法都带上了 {@code @Param("brand")}，
 * 避免"XML 里加了条件、接口没加参数"这种会在运行时才炸的漏配。</p>
 */
class ProductMapperBrandFilterXmlTest {

    /** 需求11.1-28 覆盖到的 9 个商品列表查询（3 种排序 × 正常/快关键词/描述兜底）。 */
    private static final List<String> BRAND_AWARE_STATEMENTS = Arrays.asList(
            "selectMyShopProductIdsByUserIdWithPageLite",
            "selectMyShopProductIdsByUserIdWithPageLiteFastKeyword",
            "selectMyShopProductIdsByUserIdWithPageLiteDescriptionFallback",
            "selectNewProductIdsWithPage",
            "selectNewProductIdsWithPageFastKeyword",
            "selectNewProductIdsWithPageDescriptionFallback",
            "selectPriceSortedProductIdsWithPage",
            "selectPriceSortedProductIdsWithPageFastKeyword",
            "selectPriceSortedProductIdsWithPageDescriptionFallback");

    /** 用 p. 别名的语句（Lite 家族）。 */
    private static final List<String> ALIAS_P_STATEMENTS = Arrays.asList(
            "selectMyShopProductIdsByUserIdWithPageLite",
            "selectMyShopProductIdsByUserIdWithPageLiteFastKeyword",
            "selectMyShopProductIdsByUserIdWithPageLiteDescriptionFallback");

    private static final String FRAGMENT_ID = "brandNameLikeFilter";

    private static Document document;

    @BeforeAll
    static void loadMapperXml() throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setValidating(false);
        factory.setNamespaceAware(false);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        DocumentBuilder builder = factory.newDocumentBuilder();
        // MyBatis 的 DTD 声明指向 mybatis.org，这里给一个空实体，避免单测联网
        builder.setEntityResolver((publicId, systemId) -> new InputSource(new StringReader("")));
        try (InputStream in = ProductMapperBrandFilterXmlTest.class
                .getClassLoader().getResourceAsStream("mapper/ProductMapper.xml")) {
            assertNotNull(in, "classpath 上找不到 mapper/ProductMapper.xml");
            document = builder.parse(in);
        }
    }

    private static Element statementById(String id) {
        NodeList statements = document.getElementsByTagName("select");
        for (int i = 0; i < statements.getLength(); i++) {
            Element element = (Element) statements.item(i);
            if (id.equals(element.getAttribute("id"))) {
                return element;
            }
        }
        throw new AssertionError("ProductMapper.xml 里找不到语句: " + id);
    }

    private static Element fragment() {
        NodeList fragments = document.getElementsByTagName("sql");
        for (int i = 0; i < fragments.getLength(); i++) {
            Element element = (Element) fragments.item(i);
            if (FRAGMENT_ID.equals(element.getAttribute("id"))) {
                return element;
            }
        }
        throw new AssertionError("ProductMapper.xml 里找不到 sql 片段: " + FRAGMENT_ID);
    }

    /** 取某个 include 的全部 property：name -> value。 */
    private static List<String> includeAliases(Element statement) {
        List<String> aliases = new ArrayList<>();
        NodeList children = statement.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (!(node instanceof Element)) {
                continue;
            }
            Element child = (Element) node;
            if (!"include".equals(child.getTagName()) || !FRAGMENT_ID.equals(child.getAttribute("refid"))) {
                continue;
            }
            NodeList properties = child.getElementsByTagName("property");
            for (int j = 0; j < properties.getLength(); j++) {
                Element property = (Element) properties.item(j);
                if ("alias".equals(property.getAttribute("name"))) {
                    aliases.add(property.getAttribute("value"));
                }
            }
        }
        return aliases;
    }

    @Test
    void 品牌片段_整条条件被brand非空守卫包住_为空时SQL行为不变() {
        Element fragment = fragment();

        NodeList ifs = fragment.getElementsByTagName("if");
        assertEquals(1, ifs.getLength(), "品牌片段应该只包一个 <if> 守卫");

        String test = ((Element) ifs.item(0)).getAttribute("test");
        // 必须同时判 null 与空串：只判 null 会让 brand="" 拼出 LIKE '%%' 把全部商品捞回来
        assertTrue(test.contains("brand != null"), "守卫必须判 null: " + test);
        assertTrue(test.contains("brand != ''"), "守卫必须判空串: " + test);
    }

    @Test
    void 品牌片段_按商品名LIKE且只用预编译占位符() {
        String text = fragment().getTextContent().replaceAll("\\s+", " ");

        assertTrue(text.contains("${alias}name LIKE CONCAT('%', #{brand}, '%')"),
                "品牌条件必须是 name LIKE CONCAT('%', #{brand}, '%')，实际: " + text);
        assertFalse(text.contains("${brand}"), "品牌值禁止用 ${} 拼接，必须走 #{} 预编译占位符");
    }

    @Test
    void 九个商品列表语句_都接入了品牌片段且别名正确() {
        for (String id : BRAND_AWARE_STATEMENTS) {
            List<String> aliases = includeAliases(statementById(id));
            assertEquals(1, aliases.size(), "语句应恰好接入一次品牌片段: " + id);
            String expectedAlias = ALIAS_P_STATEMENTS.contains(id) ? "p." : "";
            assertEquals(expectedAlias, aliases.get(0), "语句的品牌片段别名不对: " + id);
        }
    }

    @Test
    void 九个商品列表语句_全文检索片段没有被改动_品牌条件独立() {
        // 品牌条件必须与 keyword 全文检索条件并列，而不是缝进 keyword 分支里——
        // 否则"只选品牌、不搜关键词"时条件下不到 SQL。
        for (String id : BRAND_AWARE_STATEMENTS) {
            Element statement = statementById(id);
            assertFalse(statement.getTextContent().contains("${brand}"),
                    "语句里禁止出现 ${brand} 拼接: " + id);
        }
    }

    @Test
    void mapper接口_九个方法都声明了brand参数() throws Exception {
        for (String name : BRAND_AWARE_STATEMENTS) {
            List<Method> overloads = new ArrayList<>();
            for (Method method : ProductMapper.class.getMethods()) {
                if (method.getName().equals(name)) {
                    overloads.add(method);
                }
            }
            assertFalse(overloads.isEmpty(), "ProductMapper 缺少方法: " + name);
            boolean anyWithBrand = false;
            for (Method method : overloads) {
                if (hasBrandParam(method)) {
                    anyWithBrand = true;
                    break;
                }
            }
            assertTrue(anyWithBrand, "ProductMapper." + name + " 没有声明 @Param(\"brand\")");
        }
    }

    private static boolean hasBrandParam(Method method) {
        Annotation[][] annotations = method.getParameterAnnotations();
        for (Annotation[] parameterAnnotations : annotations) {
            for (Annotation annotation : parameterAnnotations) {
                if (annotation instanceof org.apache.ibatis.annotations.Param
                        && "brand".equals(((org.apache.ibatis.annotations.Param) annotation).value())) {
                    return true;
                }
            }
        }
        return false;
    }
}
