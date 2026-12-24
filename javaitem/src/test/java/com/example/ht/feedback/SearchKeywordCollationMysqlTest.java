package com.example.ht.feedback;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.*;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.example.ht.product.dto.ProductPageResult;
import com.example.ht.product.entity.Product;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.service.ProductService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

/** Opt-in local disposable schema only; never reads the application's datasource configuration. */
@EnabledIfSystemProperty(named="search.collation.jdbc", matches="jdbc:mysql://127\\.0\\.0\\.1:33318/codex_search_collation[?].*")
class SearchKeywordCollationMysqlTest {
    static JdbcTemplate jdbc;
    static LegacySqlCatalogSearch catalog;
    @BeforeAll static void setup() throws Exception {
        DriverManagerDataSource ds = new DriverManagerDataSource(System.getProperty("search.collation.jdbc"), "root", "");
        ds.setDriverClassName("com.mysql.cj.jdbc.Driver"); jdbc = new JdbcTemplate(ds);
        MybatisConfiguration config = new MybatisConfiguration(); config.setMapUnderscoreToCamelCase(true); config.addMapper(ProductMapper.class);
        MybatisPlusInterceptor plugins = new MybatisPlusInterceptor(); plugins.addInnerInterceptor(new PaginationInnerInterceptor()); config.addInterceptor(plugins);
        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean(); factory.setDataSource(ds); factory.setConfiguration(config);
        ProductMapper mapper = new SqlSessionTemplate(Objects.requireNonNull(factory.getObject())).getMapper(ProductMapper.class);
        List<String> fields = new ArrayList<>(); fields.add("id BIGINT PRIMARY KEY");
        for (TableFieldInfo field : TableInfoHelper.getTableInfo(Product.class).getFieldList()) {
            Class<?> type = field.getPropertyType();
            String sqlType = type == LocalDateTime.class ? "DATETIME" : Number.class.isAssignableFrom(type) ? "DECIMAL(24,6)" : type == Boolean.class ? "INT" : "LONGTEXT";
            fields.add("`" + field.getColumn() + "` " + sqlType);
        }
        jdbc.execute("CREATE TABLE IF NOT EXISTS sys_product(" + String.join(",", fields) + ") CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci");
        jdbc.execute("CREATE TABLE IF NOT EXISTS sys_product_search_code(code CHAR(12) CHARACTER SET ascii COLLATE ascii_bin PRIMARY KEY, product_id BIGINT, state INT)");
        jdbc.execute("CREATE TABLE IF NOT EXISTS sys_product_viewer(product_id BIGINT,user_id BIGINT)");
        jdbc.execute("CREATE TABLE IF NOT EXISTS user_follow(follower_id BIGINT,following_id BIGINT,status INT)");
        catalog = new LegacySqlCatalogSearch(mapper, mock(ProductService.class));
    }
    @BeforeEach void fixtures() {
        for (String table : Arrays.asList("sys_product_search_code", "sys_product_viewer", "user_follow", "sys_product")) jdbc.update("DELETE FROM " + table);
        for (int i = 1; i <= 5; i++) jdbc.update("INSERT INTO sys_product(id,create_user_id,name,description,product_code,barcode,status,deleted,viewer,is_pinned,create_time) VALUES(?,?,?,?,?,?,1,0,?,0,NOW())",
                i, i == 5 ? 8 : 7, "鞋子👟" + i, "café", "SKU-" + i, "BAR-" + i, i == 4 ? "1" : "0");
        jdbc.update("INSERT INTO user_follow VALUES(9,7,1)");
        jdbc.update("INSERT INTO sys_product_search_code VALUES('S0123456789A',1,1)");
    }
    @Test void reproducesTheReported1267WithTheOldComparison() {
        DataAccessException error = assertThrows(DataAccessException.class, () -> jdbc.queryForObject("SELECT COUNT(*) FROM sys_product_search_code WHERE code=?", Long.class, "鞋子"));
        assertTrue(error.getMostSpecificCause() instanceof SQLException);
        assertEquals(1267, ((SQLException) error.getMostSpecificCause()).getErrorCode());
    }
    @Test void chineseSearchCountsAndPaginatesWithoutLeakingPrivateOrUnfollowedProducts() {
        Map<String,String> query = new HashMap<>(); query.put("keyword", "鞋子"); query.put("size", "2");
        ProductPageResult first = catalog.search(query, null, 9L, true);
        assertEquals(3, first.getTotal()); assertEquals(2, first.getProducts().size());
        query.put("page", "2"); ProductPageResult second = catalog.search(query, null, 9L, true);
        assertEquals(3, second.getTotal()); assertEquals(1, second.getProducts().size());
    }
    @Test void codesSkuBarcodeEmojiAndAccentsStillSearchNormally() {
        for (String keyword : Arrays.asList("s0123456789a", "SKU-1", "BAR-1"))
            assertEquals(1, catalog.search(Collections.singletonMap("keyword", keyword), null, 9L, true).getTotal(), keyword);
        for (String keyword : Arrays.asList("👟", "café"))
            assertEquals(3, catalog.search(Collections.singletonMap("keyword", keyword), null, 9L, true).getTotal(), keyword);
        jdbc.update("UPDATE sys_product_search_code SET state=2");
        assertEquals(0, catalog.search(Collections.singletonMap("keyword", "S0123456789A"), null, 9L, true).getTotal());
    }
}
